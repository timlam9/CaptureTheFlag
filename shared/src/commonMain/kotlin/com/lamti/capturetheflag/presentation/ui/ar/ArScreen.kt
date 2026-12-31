package com.lamti.capturetheflag.presentation.ui.ar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.platform.ArCamera
import com.lamti.capturetheflag.presentation.ui.components.composables.ar.ArComponents
import com.lamti.capturetheflag.presentation.ui.components.composables.common.safePadding
import com.lamti.capturetheflag.presentation.ui.fragments.ar.ArMode
import com.lamti.capturetheflag.presentation.ui.fragments.ar.ArViewModel
import com.lamti.capturetheflag.presentation.ui.style.Black
import com.lamti.capturetheflag.presentation.ui.style.Blue
import com.lamti.capturetheflag.presentation.ui.style.Green
import com.lamti.capturetheflag.presentation.ui.style.Red
import com.lamti.capturetheflag.resources.Res
import com.lamti.capturetheflag.resources.cancel
import com.lamti.capturetheflag.resources.capture_the_flag
import com.lamti.capturetheflag.resources.place_flag
import com.lamti.capturetheflag.resources.search_flag
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ArScreen(mode: ArMode, onDone: () -> Unit, viewModel: ArViewModel = koinViewModel()) {
    val time by viewModel.time.collectAsState()
    val message by viewModel.message.collectAsState()
    val showPlacerButtons by viewModel.showPlacerButtons.collectAsState()
    val canCapture by viewModel.canCapture.collectAsState()
    val clearedFlags by viewModel.clearedFlags.collectAsState()
    val player by viewModel.player.collectAsState()
    val team = player.gameDetails?.team ?: Team.Unknown
    val opponents = if (team == Team.Red) Team.Green else Team.Red
    val flagToFind = remember { viewModel.opponentsFlag }

    if (mode == ArMode.Scanner) LaunchedEffect(Unit) { viewModel.startSearching() }

    Box(modifier = Modifier.fillMaxSize().background(Black)) {
        ArCamera(
            modifier = Modifier.fillMaxSize(),
            mode = mode,
            flagTeam = if (mode == ArMode.Placer) team else opponents,
            flagToFind = flagToFind.id,
            flagPosition = flagToFind.position,
            playerPosition = viewModel.playerPosition,
            clearedFlags = clearedFlags,
            listener = viewModel
        )
        ArComponents(
            contentModifier = Modifier.safePadding(),
            instructions = stringResource(if (mode == ArMode.Placer) Res.string.place_flag else Res.string.search_flag),
            time = time,
            message = message,
            arModeState = mode,
            showPlacerButtons = showPlacerButtons,
            showCaptureButton = canCapture,
            okText = stringResource(Res.string.place_flag),
            cancelText = stringResource(Res.string.cancel),
            captureText = stringResource(Res.string.capture_the_flag),
            teamColor = when (team) {
                Team.Red -> Red
                Team.Green -> Green
                Team.Unknown -> Blue
            },
            onCancelClicked = { viewModel.onCancelClicked() },
            onOkClicked = { viewModel.onOkClicked(onDone) },
            onCaptureClicked = { viewModel.onCaptureClicked(onDone) }
        )
    }
}
