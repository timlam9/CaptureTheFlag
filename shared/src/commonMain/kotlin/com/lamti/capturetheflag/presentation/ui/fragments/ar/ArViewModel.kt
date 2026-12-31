package com.lamti.capturetheflag.presentation.ui.fragments.ar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lamti.capturetheflag.domain.FlagPlacer
import com.lamti.capturetheflag.domain.GameEngine
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.domain.game.GeofenceObject
import com.lamti.capturetheflag.domain.player.Player
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.platform.ArCameraListener
import com.lamti.capturetheflag.utils.EMPTY
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val ERROR_MESSAGE = "An error occurred. Please relaunch the app and try again."
private const val PLACE_MESSAGE = "Tap to a discovered area to place your flag"
private const val SECONDS_TO_FIND_FLAG = 60

/** Places the player's flag, or finds the opponents', with what the camera of each platform reports. */
class ArViewModel(
    private val gameEngine: GameEngine,
    private val flagPlacer: FlagPlacer
) : ViewModel(), ArCameraListener {

    val player: StateFlow<Player> = gameEngine.player

    private val _message = MutableStateFlow(EMPTY)
    val message: StateFlow<String> = _message.asStateFlow()

    private val _time = MutableStateFlow(EMPTY)
    val time: StateFlow<String> = _time.asStateFlow()

    private val _canCapture = MutableStateFlow(false)
    val canCapture: StateFlow<Boolean> = _canCapture.asStateFlow()

    private val _showPlacerButtons = MutableStateFlow(false)
    val showPlacerButtons: StateFlow<Boolean> = _showPlacerButtons.asStateFlow()

    private val _clearedFlags = MutableStateFlow(0)
    val clearedFlags: StateFlow<Int> = _clearedFlags.asStateFlow()

    private var timer: Job? = null
    private var isFlagHandled = false

    val opponentsFlag: GeofenceObject
        get() = with(gameEngine.game.value.gameState) { if (player.value.gameDetails?.team == Team.Red) greenFlag else redFlag }

    val playerPosition: LatLng get() = gameEngine.livePosition.value

    /** The flag can't stay hidden for ever: after a minute next to it, it can be captured anyway. */
    fun startSearching() {
        if (timer != null) return
        timer = viewModelScope.launch {
            for (seconds in SECONDS_TO_FIND_FLAG downTo 1) {
                _time.value = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
                delay(1_000)
                if (_canCapture.value) break
            }
            _time.value = EMPTY
            if (!_canCapture.value) onFound("You discovered your opponent's flag by time's up. 'Capture' it and run to the safehouse to win the game")
        }
    }

    override fun onMessage(text: String) {
        if (!isFlagHandled) _message.value = text
    }

    override fun onFlagTapped() {
        isFlagHandled = true
        _message.value = "Your flag is placing. Please wait..."
    }

    override fun onFlagHosted(cloudAnchorID: String) {
        viewModelScope.launch {
            val position = gameEngine.getLastLocation()
            if (position != null && flagPlacer.saveFlag(cloudAnchorID, position)) {
                _message.value = "Your flag was placed successfully!"
                _showPlacerButtons.value = true
            } else {
                clearFlag(ERROR_MESSAGE)
            }
        }
    }

    override fun onFlagNotHosted() = clearFlag(ERROR_MESSAGE)

    override fun onFlagFound() =
        onFound("You discovered your opponent's flag. 'Capture' it and run to the safehouse to win the game")

    override fun onFlagNotFound() {
        if (!_canCapture.value) _message.value = "The flag was not recognised. Keep looking around until the counter hits zero"
    }

    fun onCancelClicked() = clearFlag(PLACE_MESSAGE)

    fun onOkClicked(onDone: () -> Unit) = viewModelScope.launch {
        if (flagPlacer.confirmFlag()) onDone() else _message.value = ERROR_MESSAGE
    }

    fun onCaptureClicked(onDone: () -> Unit) = viewModelScope.launch {
        gameEngine.captureFlag { captured -> if (captured) onDone() else _message.value = ERROR_MESSAGE }
    }

    private fun onFound(text: String) {
        isFlagHandled = true
        _message.value = text
        _canCapture.value = true
    }

    private fun clearFlag(text: String) {
        isFlagHandled = false
        _showPlacerButtons.value = false
        _message.value = text
        _clearedFlags.update { it + 1 }
    }
}
