package com.lamti.capturetheflag.presentation.ui.components.composables.map

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.domain.emptyPosition
import com.lamti.capturetheflag.domain.game.GamePlayer
import com.lamti.capturetheflag.domain.game.GameState
import com.lamti.capturetheflag.domain.game.ProgressState
import com.lamti.capturetheflag.domain.player.GameDetails
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.platform.GameMap
import com.lamti.capturetheflag.presentation.ui.DEFAULT_FLAG_RADIUS
import com.lamti.capturetheflag.presentation.ui.DEFAULT_GAME_RADIUS
import com.lamti.capturetheflag.presentation.ui.components.composables.common.ConfirmationDialog
import com.lamti.capturetheflag.presentation.ui.map.MapCamera
import com.lamti.capturetheflag.presentation.ui.map.MapCircle
import com.lamti.capturetheflag.presentation.ui.map.MapMarker
import com.lamti.capturetheflag.presentation.ui.map.rememberMarkerIcon
import com.lamti.capturetheflag.presentation.ui.style.Blue
import com.lamti.capturetheflag.presentation.ui.style.BlueOpacity
import com.lamti.capturetheflag.presentation.ui.style.Green
import com.lamti.capturetheflag.presentation.ui.style.GreenOpacity
import com.lamti.capturetheflag.presentation.ui.style.Red
import com.lamti.capturetheflag.presentation.ui.style.RedOpacity
import com.lamti.capturetheflag.resources.Res
import com.lamti.capturetheflag.resources.green_flag
import com.lamti.capturetheflag.resources.ic_flag
import com.lamti.capturetheflag.resources.ic_person_pin
import com.lamti.capturetheflag.resources.ic_safety
import com.lamti.capturetheflag.resources.red_flag
import com.lamti.capturetheflag.resources.safehouse
import com.lamti.capturetheflag.resources.start_game
import com.lamti.capturetheflag.resources.start_game_description
import org.jetbrains.compose.resources.stringResource

private const val SAFEHOUSE_MARKER = "safehouse"

/** The map with the safehouse, the flags and the players that this player is allowed to see. */
@Composable
fun GameMapView(
    camera: MapCamera,
    contentPadding: PaddingValues,
    isSafeHouseDraggable: Boolean,
    userID: String,
    gameDetails: GameDetails,
    gameState: GameState,
    flagRadius: Float,
    gameRadius: Float,
    otherPlayers: List<GamePlayer>,
    onReadyButtonClicked: (LatLng, Float, Float) -> Unit
) {
    val isCaptainSettingUp = gameState.state == ProgressState.Created && gameDetails.rank == GameDetails.Rank.Captain
    var shownGameRadius by remember { mutableStateOf(if (isCaptainSettingUp) gameRadius else DEFAULT_GAME_RADIUS) }
    var shownFlagRadius by remember { mutableStateOf(if (isCaptainSettingUp) flagRadius else DEFAULT_FLAG_RADIUS) }
    LaunchedEffect(gameRadius) { shownGameRadius = gameRadius }
    LaunchedEffect(flagRadius) { shownFlagRadius = flagRadius }

    var safehousePosition by remember(gameState.safehouse.position) { mutableStateOf(gameState.safehouse.position) }
    var showConfirmationDialog by remember { mutableStateOf(false) }

    val greenPlayer = rememberMarkerIcon(Res.drawable.ic_person_pin, Green)
    val redPlayer = rememberMarkerIcon(Res.drawable.ic_person_pin, Red)
    val greenFlagIcon = rememberMarkerIcon(Res.drawable.ic_flag, Green)
    val redFlagIcon = rememberMarkerIcon(Res.drawable.ic_flag, Red)
    val safehouseIcon = rememberMarkerIcon(Res.drawable.ic_safety, Blue)
    val redFlagTitle = stringResource(Res.string.red_flag)
    val greenFlagTitle = stringResource(Res.string.green_flag)
    val safehouseTitle = stringResource(Res.string.safehouse)

    val redFlag = gameState.redFlag.takeIf { it.position != emptyPosition() && (gameDetails.team == Team.Red || it.isDiscovered) }
    val greenFlag = gameState.greenFlag.takeIf { it.position != emptyPosition() && (gameDetails.team == Team.Green || it.isDiscovered) }

    val markers = buildList {
        add(MapMarker(SAFEHOUSE_MARKER, safehousePosition, safehouseTitle, safehouseIcon, isSafeHouseDraggable))
        // A captured flag moves with its player.
        if (redFlag != null && gameState.redFlagCaptured == null) add(MapMarker("red_flag", redFlag.position, redFlagTitle, redFlagIcon))
        if (greenFlag != null && gameState.greenFlagCaptured == null) add(MapMarker("green_flag", greenFlag.position, greenFlagTitle, greenFlagIcon))
        otherPlayers.forEach { player ->
            val flag = when (player.id) {
                gameState.redFlagCaptured -> redFlagIcon
                gameState.greenFlagCaptured -> greenFlagIcon
                else -> null
            }
            if (player.id != userID && player.team == gameDetails.team) {
                add(MapMarker("player_${player.id}", player.position, player.username, if (player.team == Team.Green) greenPlayer else redPlayer))
            }
            if (flag != null) add(MapMarker("captured_${player.id}", player.position, player.username, flag))
        }
    }
    val circles = buildList {
        add(MapCircle("game", safehousePosition, shownGameRadius.toDouble(), strokeColor = Blue, strokeWidth = 10f))
        add(MapCircle("safehouse", safehousePosition, shownFlagRadius.toDouble(), strokeColor = Blue, fillColor = BlueOpacity))
        redFlag?.let { add(MapCircle("red_flag", it.position, shownFlagRadius.toDouble(), Color.Red, RedOpacity)) }
        greenFlag?.let { add(MapCircle("green_flag", it.position, shownFlagRadius.toDouble(), Color.Green, GreenOpacity)) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GameMap(
            modifier = Modifier.fillMaxSize(),
            camera = camera,
            markers = markers,
            circles = circles,
            isDarkTheme = isSystemInDarkTheme(),
            onMarkerDragged = { id, position -> if (id == SAFEHOUSE_MARKER) safehousePosition = position }
        )
        GameConfiguration(
            modifier = Modifier
                .padding(contentPadding)
                .padding(20.dp)
                .align(Alignment.BottomCenter),
            gameState = gameState.state,
            playerRank = gameDetails.rank,
            onFlagRadiusValueChange = { shownFlagRadius = it },
            onGameRadiusValueChange = { shownGameRadius = it },
            onReadyButtonClicked = { showConfirmationDialog = true }
        )
        ConfirmationDialog(
            title = stringResource(Res.string.start_game),
            description = stringResource(Res.string.start_game_description),
            showDialog = showConfirmationDialog,
            onNegativeDialogClicked = { showConfirmationDialog = false },
            onPositiveButtonClicked = {
                showConfirmationDialog = false
                onReadyButtonClicked(safehousePosition, shownGameRadius, shownFlagRadius)
            }
        )
    }
}
