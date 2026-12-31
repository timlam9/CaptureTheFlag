package com.lamti.capturetheflag.domain.session

import com.lamti.capturetheflag.domain.FirestoreRepository
import com.lamti.capturetheflag.domain.GameEngine.Companion.GREEN_FLAG_GEOFENCE_ID
import com.lamti.capturetheflag.domain.GameEngine.Companion.RED_FLAG_GEOFENCE_ID
import com.lamti.capturetheflag.domain.GameEngine.Companion.SAFEHOUSE_GEOFENCE_ID
import com.lamti.capturetheflag.domain.game.Flag
import com.lamti.capturetheflag.domain.game.ProgressState
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.platform.Notifier
import com.lamti.capturetheflag.platform.Sound
import com.lamti.capturetheflag.platform.SoundPlayer
import com.lamti.capturetheflag.utils.EMPTY
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** What happens when the player walks into a flag's area or the safehouse, or out of them. */
class GeofenceEvents(
    private val firestoreRepository: FirestoreRepository,
    private val notifier: Notifier,
    private val soundPlayer: SoundPlayer,
    private val scope: CoroutineScope,
    private val isAppInForeground: () -> Boolean
) {

    private var entered = emptySet<String>()

    private val _enteredGeofenceID = MutableStateFlow(EMPTY)
    val enteredGeofenceID: StateFlow<String> = _enteredGeofenceID

    fun onEntered(ids: Set<String>) {
        update(entered + ids)
        if (RED_FLAG_GEOFENCE_ID in ids) onFlagEntered(Flag.Red)
        if (GREEN_FLAG_GEOFENCE_ID in ids) onFlagEntered(Flag.Green)
        if (SAFEHOUSE_GEOFENCE_ID in ids) scope.launch { winWithCapturedFlag() }
    }

    fun onExited(ids: Set<String>) = update(entered - ids)

    fun clear() = update(emptySet())

    private fun update(ids: Set<String>) {
        entered = ids
        _enteredGeofenceID.value = ids.firstOrNull { it == RED_FLAG_GEOFENCE_ID || it == GREEN_FLAG_GEOFENCE_ID }
            ?: ids.firstOrNull() ?: EMPTY
    }

    private fun onFlagEntered(flag: Flag) = scope.launch {
        val details = firestoreRepository.getPlayer()?.gameDetails ?: return@launch
        val isOpponentsFlag = details.team == Team.Red && flag == Flag.Green || details.team == Team.Green && flag == Flag.Red
        if (!isOpponentsFlag) return@launch
        var isCaptured = false
        firestoreRepository.updateGame(details.gameID) { game ->
            game.copy(
                gameState = when (flag) {
                    Flag.Green -> {
                        isCaptured = game.gameState.greenFlagCaptured != null
                        game.gameState.copy(greenFlag = game.gameState.greenFlag.copy(isDiscovered = true))
                    }
                    Flag.Red -> {
                        isCaptured = game.gameState.redFlagCaptured != null
                        game.gameState.copy(redFlag = game.gameState.redFlag.copy(isDiscovered = true))
                    }
                }
            )
        }
        if (isCaptured) return@launch
        if (isAppInForeground()) soundPlayer.play(Sound.FlagFound)
        else notifier.notify(
            title = "You found the $flag flag",
            content = "Tap here to start searching for it with your camera",
            sound = Sound.FlagFound
        )
    }

    private suspend fun winWithCapturedFlag() {
        val player = firestoreRepository.getPlayer() ?: return
        val details = player.gameDetails ?: return
        firestoreRepository.updateGame(details.gameID) { game ->
            val winners = when {
                game.gameState.state != ProgressState.Started -> return@updateGame game
                player.userID == game.gameState.greenFlagCaptured && details.team == Team.Red -> Team.Red
                player.userID == game.gameState.redFlagCaptured && details.team == Team.Green -> Team.Green
                else -> return@updateGame game
            }
            game.copy(gameState = game.gameState.copy(state = ProgressState.Ended, winners = winners))
        }
    }
}
