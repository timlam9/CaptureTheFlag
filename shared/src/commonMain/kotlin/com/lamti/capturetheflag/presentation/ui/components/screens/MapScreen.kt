package com.lamti.capturetheflag.presentation.ui.components.screens

import com.lamti.capturetheflag.presentation.ui.components.composables.map.GameMapView
import com.lamti.capturetheflag.presentation.ui.map.MapCamera
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.domain.game.GamePlayer
import com.lamti.capturetheflag.domain.game.GameState
import com.lamti.capturetheflag.domain.player.GameDetails
import com.lamti.capturetheflag.presentation.ui.components.composables.common.InstructionsCard
import com.lamti.capturetheflag.presentation.ui.components.composables.map.ActionButtons
import com.lamti.capturetheflag.presentation.ui.components.composables.map.InfoBar
import com.lamti.capturetheflag.presentation.ui.components.composables.map.SettingFlags

@Composable
fun MapScreen(
    userID: String,
    gameDetails: GameDetails,
    gameState: GameState,
    flagRadius: Float,
    gameRadius: Float,
    canPlaceFlag: Boolean,
    initialPosition: LatLng,
    livePosition: LatLng,
    isSafehouseDraggable: Boolean,
    otherPlayers: List<GamePlayer>,
    showBattleButton: String,
    canJoinBattle: Boolean,
    showArFlagButton: Boolean,
    lost: Boolean,
    greenPlayersCount: Int,
    redPlayersCount: Int,
    enterBattleScreen: Boolean,
    enterGameOverScreen: Boolean,
    onEnterBattleScreen: () -> Unit,
    onEnterGameOverScreen: () -> Unit,
    onArScannerButtonClicked: () -> Unit,
    onSettingFlagsButtonClicked: () -> Unit,
    onReadyButtonClicked: (LatLng, Float, Float) -> Unit,
    onBattleButtonClicked: () -> Unit,
    onSettingsClicked: () -> Unit
) {
    val camera = remember { MapCamera(initialPosition) }
    // The insets of the screen's edges, for the map to go under them and the buttons not to.
    val contentPadding = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()

    LaunchedEffect(initialPosition) { camera.moveTo(initialPosition, isAnimated = false) }
    RedirectToBattleScreenIfNeeded(
        enterBattleScreen = enterBattleScreen,
        onEnterBattleScreen = onEnterBattleScreen
    )
    RedirectToGameOverScreenIfNeeded(
        enterGameOverScreen = enterGameOverScreen,
        onEnterGameOverScreen = onEnterGameOverScreen
    )

    GameMapView(
        camera = camera,
        contentPadding = contentPadding,
        isSafeHouseDraggable = isSafehouseDraggable,
        userID = userID,
        gameDetails = gameDetails,
        gameState = gameState,
        flagRadius = flagRadius,
        gameRadius = gameRadius,
        otherPlayers = otherPlayers,
        onReadyButtonClicked = onReadyButtonClicked
    )
    Box(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
        TopBar(
            gameDetails = gameDetails,
            redPlayersCount = redPlayersCount,
            greenPlayersCount = greenPlayersCount,
            gameState = gameState,
            canPlaceFlag = canPlaceFlag,
            onSettingsClicked = onSettingsClicked,
            onGpsClicked = { camera.moveTo(livePosition, isAnimated = true) }
        )
        SettingFlags(
            modifier = Modifier.align(Alignment.BottomCenter),
            gameState = gameState.state,
            playerGameDetails = gameDetails,
            redFlagIsPlaced = gameState.redFlag.isPlaced,
            greenFlagIsPlaced = gameState.greenFlag.isPlaced,
            canPlaceFlag = canPlaceFlag,
            onSettingFlagsButtonClicked = onSettingFlagsButtonClicked
        )
        ActionButtons(
            modifier = Modifier.align(Alignment.Center),
            buttonModifier = Modifier.align(Alignment.BottomCenter),
            lost = lost,
            team = gameDetails.team,
            showBattleButton = showBattleButton,
            canJoinBattle = canJoinBattle,
            showArFlagButton = showArFlagButton,
            onArScannerButtonClicked = onArScannerButtonClicked,
            onBattleButtonClicked = onBattleButtonClicked
        )
    }
}

@Composable
private fun TopBar(
    gameDetails: GameDetails,
    redPlayersCount: Int,
    greenPlayersCount: Int,
    gameState: GameState,
    canPlaceFlag: Boolean,
    onSettingsClicked: () -> Unit,
    onGpsClicked: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceAround
    ) {
        InfoBar(
            team = gameDetails.team,
            redPlayersCount = redPlayersCount,
            greenPlayersCount = greenPlayersCount,
            onSettingsClicked = onSettingsClicked,
            onGpsClicked = onGpsClicked
        )
        InstructionsCard(
            team = gameDetails.team,
            rank = gameDetails.rank,
            state = gameState.state,
            canPlaceFlag = canPlaceFlag,
            isRedFlagPlaced = gameState.redFlag.isPlaced,
            isGreenFlagPlaced = gameState.greenFlag.isPlaced,
            redFlagCaptured = gameState.redFlagCaptured,
            greenFlagCaptured = gameState.greenFlagCaptured,
        )
    }
}

@Composable
private fun RedirectToBattleScreenIfNeeded(enterBattleScreen: Boolean, onEnterBattleScreen: () -> Unit) {
    if (enterBattleScreen) {
        LaunchedEffect(key1 = enterBattleScreen) {
            onEnterBattleScreen()
        }
    }
}

@Composable
private fun RedirectToGameOverScreenIfNeeded(enterGameOverScreen: Boolean, onEnterGameOverScreen: () -> Unit) {
    if (enterGameOverScreen) {
        LaunchedEffect(key1 = enterGameOverScreen) {
            onEnterGameOverScreen()
        }
    }
}
