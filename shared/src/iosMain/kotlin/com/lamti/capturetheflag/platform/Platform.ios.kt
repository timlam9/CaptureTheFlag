package com.lamti.capturetheflag.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.lamti.capturetheflag.data.location.GeofencingRepository
import com.lamti.capturetheflag.data.location.IosLocationRepository
import com.lamti.capturetheflag.data.location.LiveGeofencing
import com.lamti.capturetheflag.data.location.LocationRepository
import com.lamti.capturetheflag.domain.session.GameSession
import com.lamti.capturetheflag.utils.LOGGER_TAG
import io.github.aakira.napier.Napier
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import okio.Path.Companion.toPath
import org.jetbrains.skia.Image
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.ARKit.ARWorldTrackingConfiguration
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.CoreGraphics.CGAffineTransformMakeScale
import platform.CoreGraphics.CGAffineTransformMakeTranslation
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectMake
import platform.CoreImage.CIColor
import platform.CoreImage.CIContext
import platform.CoreImage.CIFilter
import platform.CoreImage.CIImage
import platform.CoreImage.createCGImage
import platform.CoreImage.filterWithName
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUUID
import platform.Foundation.NSUserDomainMask
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Foundation.setValue
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import platform.posix.memcpy
import kotlin.concurrent.Volatile

private const val QR_CODE_SIZE = 300.0
private const val SOUND_TYPE = "caf"
private const val QR_CODE_MARGIN = 3.0

actual val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

actual val platformModule: Module = module {
    single {
        PreferenceDataStoreFactory.createWithPath {
            val documents = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).first()
            "$documents/captureTheFlagDataStore.preferences_pb".toPath()
        }
    }
    single { IosLocationRepository(get()) }
    single<LocationRepository> { get<IosLocationRepository>() }
    single<GeofencingRepository> { LiveGeofencing(get(), get(), get()) }
    single<Notifier> { IosNotifier() }
    single<SoundPlayer> { IosSoundPlayer(get()) }
    single<BackgroundGame> { IosBackgroundGame(get(), get(), get()) }
    single<ArSupport> { IosArSupport() }
}

@Volatile private var isInForeground = true

/** The application itself only answers on the main thread, and the game asks from others. */
fun observeAppState() {
    val center = NSNotificationCenter.defaultCenter
    center.addObserverForName(UIApplicationDidBecomeActiveNotification, null, null) { isInForeground = true }
    center.addObserverForName(UIApplicationDidEnterBackgroundNotification, null, null) { isInForeground = false }
}

actual fun isAppInForeground(): Boolean = isInForeground

actual fun createQrCode(text: String): ImageBitmap? {
    val filter = CIFilter.filterWithName("CIQRCodeGenerator") ?: return null
    @Suppress("CAST_NEVER_SUCCEEDS")
    filter.setValue((text as NSString).dataUsingEncoding(NSUTF8StringEncoding), forKey = "inputMessage")
    val squares = filter.outputImage ?: return null
    // The cameras need an empty margin around the code.
    val area = squares.extent.useContents { CGRectMake(0.0, 0.0, size.width + 2 * QR_CODE_MARGIN, size.height + 2 * QR_CODE_MARGIN) }
    val code = squares.imageByApplyingTransform(CGAffineTransformMakeTranslation(QR_CODE_MARGIN, QR_CODE_MARGIN))
        .imageByCompositingOverImage(CIImage.imageWithColor(CIColor.whiteColor).imageByCroppingToRect(area))
    // One pixel for each square, so it has to grow.
    val scale = QR_CODE_SIZE / code.extent.useContents { size.width }
    val scaled = code.imageByApplyingTransform(CGAffineTransformMakeScale(scale, scale))
    val image = CIContext().createCGImage(scaled, scaled.extent) ?: return null
    val bytes = UIImagePNGRepresentation(UIImage.imageWithCGImage(image))?.toByteArray()
    CGImageRelease(image)
    return bytes?.let { Image.makeFromEncoded(it).toComposeImageBitmap() }
}

internal fun NSData.toByteArray(): ByteArray = ByteArray(length.toInt()).also { bytes ->
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
}

internal fun ByteArray.toNSData(): NSData = usePinned { NSData.create(bytes = it.addressOf(0), length = size.convert()) }

private class IosSoundPlayer(private val scope: CoroutineScope) : SoundPlayer {

    // A player stops as soon as nobody holds it.
    private val players = mutableMapOf<Sound, AVAudioPlayer>()

    override fun play(sound: Sound) {
        scope.launch(Dispatchers.Main) {
            val player = players.getOrPut(sound) {
                AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, null)
                val url = NSBundle.mainBundle.URLForResource(sound.file, withExtension = SOUND_TYPE) ?: return@launch
                AVAudioPlayer(contentsOfURL = url, error = null)
            }
            player.currentTime = 0.0
            player.play()
        }
    }
}

private class IosNotifier : Notifier {

    override fun notify(title: String, content: String, sound: Sound) {
        val notification = UNMutableNotificationContent().apply {
            setTitle(title)
            setBody(content)
            setSound(UNNotificationSound.soundNamed("${sound.file}.$SOUND_TYPE"))
        }
        val request = UNNotificationRequest.requestWithIdentifier(NSUUID().UUIDString, notification, trigger = null)
        UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(request) { error ->
            if (error != null) Napier.e("[$LOGGER_TAG] Notification error: ${error.localizedDescription}")
        }
    }
}

/** iOS keeps the app running for as long as it follows the player's location. */
private class IosBackgroundGame(
    private val locationRepository: IosLocationRepository,
    private val gameSession: GameSession,
    private val scope: CoroutineScope
) : BackgroundGame {

    override fun start() {
        scope.launch { locationRepository.setBackgroundUpdates(true) }
        gameSession.start()
    }

    override fun stop(isGameOver: Boolean) {
        gameSession.stop(isGameOver)
        scope.launch { locationRepository.setBackgroundUpdates(false) }
    }
}

private class IosArSupport : ArSupport {

    override suspend fun isSupported(): Boolean = ARWorldTrackingConfiguration.isSupported()
}
