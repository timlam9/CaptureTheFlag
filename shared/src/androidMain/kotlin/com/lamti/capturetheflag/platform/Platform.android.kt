package com.lamti.capturetheflag.platform

import android.app.ActivityManager
import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.google.android.gms.location.LocationServices
import com.google.ar.core.ArCoreApk
import com.google.zxing.BarcodeFormat
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import com.lamti.capturetheflag.data.authentication.AndroidSocialLogin
import com.lamti.capturetheflag.data.authentication.SocialLogin
import com.lamti.capturetheflag.data.location.AndroidLocationRepository
import com.lamti.capturetheflag.data.location.GeofencingRepository
import com.lamti.capturetheflag.data.location.LocationRepository
import com.lamti.capturetheflag.data.location.geofences.AndroidGeofencingRepository
import com.lamti.capturetheflag.data.location.service.AndroidBackgroundGame
import com.lamti.capturetheflag.data.location.service.NotificationHelper
import com.lamti.capturetheflag.shared.R
import com.lamti.capturetheflag.utils.LOGGER_TAG
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module

private const val QR_CODE_SIZE = 300

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("captureTheFlagDataStore")

actual val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

actual val platformModule: Module = module {
    single { androidContext().dataStore }
    single<LocationRepository> {
        AndroidLocationRepository(LocationServices.getFusedLocationProviderClient(androidContext()))
    }
    single<GeofencingRepository> {
        AndroidGeofencingRepository(androidContext(), LocationServices.getGeofencingClient(androidContext()), get())
    }
    single { AndroidSocialLogin(androidContext()) } binds arrayOf(SocialLogin::class)
    single { NotificationHelper(androidContext()) } binds arrayOf(Notifier::class)
    single<SoundPlayer> { AndroidSoundPlayer(androidContext()) }
    single { AndroidBackgroundGame(androidContext(), get()) } binds arrayOf(BackgroundGame::class)
    single<ArSupport> { AndroidArSupport(androidContext()) }
}

actual fun isAppInForeground(): Boolean {
    val process = ActivityManager.RunningAppProcessInfo()
    ActivityManager.getMyMemoryState(process)
    return process.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND ||
        process.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
}

actual fun createQrCode(text: String): ImageBitmap? = try {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, QR_CODE_SIZE, QR_CODE_SIZE)
    val pixels = IntArray(QR_CODE_SIZE * QR_CODE_SIZE) {
        if (matrix[it % QR_CODE_SIZE, it / QR_CODE_SIZE]) Color.BLACK else Color.WHITE
    }
    createBitmap(QR_CODE_SIZE, QR_CODE_SIZE, Bitmap.Config.RGB_565).apply {
        setPixels(pixels, 0, QR_CODE_SIZE, 0, 0, QR_CODE_SIZE, QR_CODE_SIZE)
    }.asImageBitmap()
} catch (e: WriterException) {
    Napier.e("[$LOGGER_TAG] QR code error: ${e.message}")
    null
}

private val Sound.resource
    get() = when (this) {
        Sound.BattleFound -> R.raw.battle_found
        Sound.FlagFound -> R.raw.flag_found
        Sound.GameOver -> R.raw.game_over
        Sound.Punch -> R.raw.punch
        Sound.StartGame -> R.raw.start_game
    }

fun Sound.uri(context: Context): Uri =
    Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/$resource")

private class AndroidSoundPlayer(private val context: Context) : SoundPlayer {

    override fun play(sound: Sound) {
        MediaPlayer.create(context, sound.resource)?.apply {
            setOnCompletionListener { it.release() }
            start()
        }
    }
}

private class AndroidArSupport(private val context: Context) : ArSupport {

    override suspend fun isSupported(): Boolean {
        // The first answer may need the network, so ARCore wants to be asked again.
        repeat(15) {
            val availability = ArCoreApk.getInstance().checkAvailability(context)
            if (!availability.isTransient) return availability.isSupported
            delay(200)
        }
        return false
    }
}
