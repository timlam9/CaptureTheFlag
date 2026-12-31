package com.lamti.capturetheflag.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.presentation.ui.fragments.ar.ArMode
import com.lamti.capturetheflag.presentation.ui.map.MapCamera
import com.lamti.capturetheflag.presentation.ui.map.MapCircle
import com.lamti.capturetheflag.presentation.ui.map.MapMarker
import kotlinx.coroutines.CoroutineDispatcher
import org.koin.core.module.Module

/** Everything that Android and iOS do in their own way. */

enum class Sound(val file: String) {
    BattleFound("battle_found"),
    FlagFound("flag_found"),
    GameOver("game_over"),
    Punch("punch"),
    StartGame("start_game")
}

interface SoundPlayer {

    fun play(sound: Sound)
}

interface Notifier {

    fun notify(title: String, content: String, sound: Sound)
}

/** Keeps the game running while the phone is locked or shows another app. */
interface BackgroundGame {

    fun start()

    fun stop(isGameOver: Boolean)
}

interface ArSupport {

    /** Whether this phone can place and find flags with its camera. */
    suspend fun isSupported(): Boolean
}

interface LocationAccess {

    /** Whether the phone's location is on. */
    fun isLocationOn(): Boolean

    /**
     * Asks for whatever the game still needs to follow the player.
     * @param canOpenSettings when only the phone's settings can change the player's earlier answer.
     */
    fun request(canOpenSettings: Boolean)

    fun requestNotifications()
}

interface ArCameraListener {

    fun onMessage(text: String)

    fun onFlagTapped()

    fun onFlagHosted(cloudAnchorID: String)

    fun onFlagNotHosted()

    fun onFlagFound()

    fun onFlagNotFound()
}

expect val ioDispatcher: CoroutineDispatcher

expect val platformModule: Module

expect fun isAppInForeground(): Boolean

expect fun createQrCode(text: String): ImageBitmap?

@Composable
expect fun rememberLocationAccess(onGranted: () -> Unit): LocationAccess

@Composable
expect fun QrCodeCamera(modifier: Modifier, onCodeScanned: (String) -> Unit)

@Composable
expect fun GameMap(
    modifier: Modifier,
    camera: MapCamera,
    markers: List<MapMarker>,
    circles: List<MapCircle>,
    isDarkTheme: Boolean,
    onMarkerDragged: (id: String, position: LatLng) -> Unit
)

/**
 * The camera with the flags on top of it.
 * @param flagToFind the cloud anchor of the opponents' flag, for [ArMode.Scanner]. Only Android has cloud anchors:
 * iOS shows the flag towards [flagPosition], and a flag that was placed with it has no anchor.
 * @param clearedFlags increases every time that the placed flag has to be removed.
 */
@Composable
expect fun ArCamera(
    modifier: Modifier,
    mode: ArMode,
    flagTeam: Team,
    flagToFind: String,
    flagPosition: LatLng,
    playerPosition: LatLng,
    clearedFlags: Int,
    listener: ArCameraListener
)
