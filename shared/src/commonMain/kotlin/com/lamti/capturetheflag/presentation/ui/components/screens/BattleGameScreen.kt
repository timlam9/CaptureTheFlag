package com.lamti.capturetheflag.presentation.ui.components.screens

import com.lamti.capturetheflag.platform.SoundPlayer
import com.lamti.capturetheflag.platform.Sound
import org.jetbrains.compose.resources.DrawableResource
import com.lamti.capturetheflag.resources.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.lamti.capturetheflag.presentation.ui.components.composables.common.DefaultButton
import com.lamti.capturetheflag.presentation.ui.components.composables.common.PulseInteractor
import com.lamti.capturetheflag.presentation.ui.style.Red
import com.lamti.capturetheflag.utils.EMPTY
import kotlinx.coroutines.delay

@Composable
fun BattleGameScreen(
    modifier: Modifier = Modifier,
    soundPlayer: SoundPlayer,
    color: Color = Red,
    winner: String = EMPTY,
    isPlayerReady: Boolean = false,
    battleStarted: Boolean = false,
    countdownSeconds: Int? = null,
    playerCount: Int = 2,
    expirySeconds: Int? = null,
    multiplayer: Boolean = false,
    onReadyClicked: () -> Unit,
    onWinnerFound: ((Boolean) -> Unit) -> Unit,
) {
    TapTheFlag(
        modifier = modifier,
        soundPlayer = soundPlayer,
        color = color,
        isPlayerReady = isPlayerReady,
        battleStarted = battleStarted && winner == EMPTY,
        countdownSeconds = countdownSeconds,
        playerCount = playerCount,
        expirySeconds = expirySeconds,
        multiplayer = multiplayer,
        onReadyClicked = onReadyClicked,
        onWinnerFound = onWinnerFound
    )
}

@Composable
fun TapTheFlag(
    modifier: Modifier = Modifier,
    soundPlayer: SoundPlayer,
    animationTime: Int = 300,
    animationDelayTime: Int = 0,
    winnerTaps: Int = 5,
    color: Color,
    isPlayerReady: Boolean,
    battleStarted: Boolean,
    countdownSeconds: Int? = null,
    playerCount: Int = 2,
    expirySeconds: Int? = null,
    multiplayer: Boolean = false,
    onReadyClicked: () -> Unit,
    onWinnerFound: ((Boolean) -> Unit) -> Unit
) {
    var timesTaped by remember { mutableStateOf(0) }
    var finishingClaimPending by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var startPulseAnimation by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        var initialOffset by remember { mutableStateOf(Offset(maxWidth.value / 2 - 10, maxHeight.value / 2 - 10)) }
        var randomOffset by remember { mutableStateOf(Offset(maxWidth.value / 2 - 10, maxHeight.value / 2 - 10)) }

        val iconLocation by animateOffsetAsState(
            targetValue = if (visible) initialOffset else randomOffset,
            animationSpec = tween(animationTime, animationDelayTime, easing = LinearOutSlowInEasing)
        )

        LaunchedEffect(visible) {
            if (!battleStarted) return@LaunchedEffect
            delay(500)
            visible = !visible
            initialOffset = getRandomOffset(maxWidth.value, maxHeight.value)
            randomOffset = getRandomOffset(maxWidth.value, maxHeight.value)
        }

        LaunchedEffect(battleStarted) {
            if (battleStarted) {
                // Start flag's animation
                visible = !visible
            }
        }

        PulseInteractor(
            modifier = Modifier.offset(iconLocation.x.dp - maxWidth / 5, iconLocation.y.dp - maxHeight / 10),
            color = color,
            startAnimation = startPulseAnimation,
            onAnimationEnd = {
                startPulseAnimation = false
            }
        )

        FlagIcon(
            modifier = Modifier.offset(iconLocation.x.dp, iconLocation.y.dp),
            tint = color,
            isClickable = battleStarted && !finishingClaimPending,
            onIconClicked = {
                if (!battleStarted || finishingClaimPending) return@FlagIcon
                timesTaped += 1
                soundPlayer.play(Sound.Punch)
                startPulseAnimation = true
                if (timesTaped >= winnerTaps) {
                    finishingClaimPending = true
                    onWinnerFound { accepted ->
                        if (!accepted) {
                            timesTaped = winnerTaps - 1
                            finishingClaimPending = false
                        }
                    }
                }
            }
        )
        Text(
            modifier = Modifier.padding(20.dp),
            text = buildAnnotatedString {
                append("Tap on the flag $winnerTaps times to win the battle: ")
                withStyle(style = SpanStyle(fontWeight = FontWeight.Bold, color = color)) {
                    append(timesTaped.toString())
                }
            }
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!battleStarted) {
                if (multiplayer) {
                    Text(stringResource(Res.string.battle_participants, playerCount))
                    Text(
                        text = if (countdownSeconds != null)
                            stringResource(Res.string.battle_countdown, countdownSeconds)
                        else stringResource(Res.string.battle_waiting_ready),
                        modifier = Modifier.padding(vertical = 16.dp),
                        fontWeight = FontWeight.Bold
                    )
                } else if (isPlayerReady) {
                    Text(stringResource(Res.string.battle_waiting_opponent))
                }
            }
            // A running countdown starts the battle, so only a waiting or a started one can be cancelled.
            if (expirySeconds != null && countdownSeconds == null) {
                Text(stringResource(Res.string.battle_expires, expirySeconds), modifier = Modifier.padding(vertical = 8.dp))
            }
            AnimatedVisibility(visible = !isPlayerReady && !battleStarted) {
                DefaultButton(text = "Ready") {
                    onReadyClicked()
                }
            }
        }
    }
}

private const val FLAG_SIZE = 32
private const val SIDE_SPACE = 16
private const val TOP_SPACE = 72
private const val BOTTOM_SPACE = 72

/** A place where the whole flag is on the screen, and clear of the texts. */
private fun getRandomOffset(screenWidth: Float, screenHeight: Float): Offset {
    val maxX = (screenWidth - FLAG_SIZE - SIDE_SPACE).toInt().coerceAtLeast(SIDE_SPACE)
    val maxY = (screenHeight - FLAG_SIZE - BOTTOM_SPACE).toInt().coerceAtLeast(TOP_SPACE)
    return Offset((SIDE_SPACE..maxX).random().toFloat(), (TOP_SPACE..maxY).random().toFloat())
}

@Composable
private fun FlagIcon(
    modifier: Modifier = Modifier,
    isClickable: Boolean = false,
    icon: DrawableResource = Res.drawable.ic_flag,
    tint: Color,
    onIconClicked: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    Icon(
        modifier = modifier.clickable(
            enabled = isClickable,
            interactionSource = interactionSource,
            indication = null
        ) {
            onIconClicked()
        },
        painter = painterResource(icon),
        tint = tint,
        contentDescription = "flag icon"
    )
}

