package com.lamti.capturetheflag.presentation.ui.components.navigation

import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.lamti.capturetheflag.R
import com.lamti.capturetheflag.domain.game.BattleMiniGame
import com.lamti.capturetheflag.domain.game.BattleState
import com.lamti.capturetheflag.domain.player.GameDetails
import com.lamti.capturetheflag.domain.player.Player
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.presentation.ui.DatastoreHelper
import com.lamti.capturetheflag.presentation.ui.components.composables.common.PortraitWidth
import com.lamti.capturetheflag.presentation.ui.components.screens.BattleGameScreen
import com.lamti.capturetheflag.presentation.ui.components.screens.BattleWonScreen
import com.lamti.capturetheflag.presentation.ui.components.screens.ChooseTeamScreen
import com.lamti.capturetheflag.presentation.ui.components.screens.CreateGameScreen
import com.lamti.capturetheflag.presentation.ui.components.screens.GameOverScreen
import com.lamti.capturetheflag.presentation.ui.components.screens.JoinGameScreen
import com.lamti.capturetheflag.presentation.ui.components.screens.MapScreen
import com.lamti.capturetheflag.presentation.ui.components.screens.MenuScreen
import com.lamti.capturetheflag.presentation.ui.components.screens.StartingGameScreen
import com.lamti.capturetheflag.presentation.ui.fragments.maps.MapViewModel
import com.lamti.capturetheflag.presentation.ui.playSound
import com.lamti.capturetheflag.presentation.ui.popNavigate
import com.lamti.capturetheflag.presentation.ui.style.Green
import com.lamti.capturetheflag.presentation.ui.style.Red
import com.lamti.capturetheflag.utils.EMPTY
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val battleFoundSound: Uri = Uri.parse("android.resource://com.lamti.capturetheflag/" + R.raw.battle_found)

@Composable
fun GameNavigation(
    viewModel: MapViewModel,
    navController: NavHostController,
    coroutineScope: CoroutineScope,
    dataStore: DatastoreHelper,
    onLogoutClicked: () -> Unit,
    onSettingFlagsButtonClicked: () -> Unit,
    onArScannerButtonClicked: () -> Unit,
    onSettingsClicked: () -> Unit
) {
    val qrCodeImage by viewModel.qrCodeBitmap.collectAsState()
    val initialScreen by viewModel.initialScreen.collectAsState()
    val player by viewModel.player.collectAsState()
    val canPlaceFlag by viewModel.canPlaceFlag.collectAsState()
    val initialPosition by viewModel.initialPosition.collectAsState()
    val livePosition by viewModel.livePosition.collectAsState()
    val isSafehouseDraggable by viewModel.isSafehouseDraggable.collectAsState()
    val otherPlayers by viewModel.otherPlayers.collectAsState()
    val showBattleButton by viewModel.showBattleButton.collectAsState()
    val showArFlagButton by viewModel.showArFlagButton.collectAsState()
    val enterBattleScreen by viewModel.enterBattleScreen.collectAsState()
    val battleWinner by viewModel.battleWinner.collectAsState()
    val battleWinnerID by viewModel.battleWinnerID.collectAsState()
    val battleRequestInProgress by viewModel.battleRequestInProgress.collectAsState()
    val battleRequestFailed by viewModel.battleRequestFailed.collectAsState()
    val battleState by viewModel.battleState.collectAsState()
    val battleCountdownSeconds by viewModel.battleCountdownSeconds.collectAsState()
    val battlePlayerCount by viewModel.battlePlayerCount.collectAsState()
    val battleExpirySeconds by viewModel.battleExpirySeconds.collectAsState()
    val canJoinBattle by viewModel.canJoinBattle.collectAsState()
    val multiplayerBattle = viewModel.game.value.battles.firstOrNull { battle ->
        battle.players.any { it.id == player.userID }
    }?.multiplayer == true
    val isPlayerReadyToBattle by viewModel.isPlayerReadyToBattle.collectAsState()
    val enterGameOverScreen by viewModel.enterGameOverScreen.collectAsState()
    val context = LocalContext.current

    val onBattleActionResult: (Boolean) -> Unit = { accepted ->
        if (!accepted) {
            Toast.makeText(context, R.string.battle_action_failed, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(battleRequestFailed) {
        if (battleRequestFailed) {
            Toast.makeText(context, R.string.battle_request_failed, Toast.LENGTH_SHORT).show()
            viewModel.clearBattleRequestFailure()
        }
    }
    LaunchedEffect(key1 = true) { dataStore.saveHasGameFound(false) }
    LaunchedEffect(key1 = showBattleButton) {
        if (showBattleButton.isNotEmpty()) {
            context.playSound(battleFoundSound)
        }
    }
    val hasGameFound by dataStore.hasGameFound.collectAsState(initial = false)

    NavHost(
        navController = navController,
        startDestination = initialScreen.route,
    ) {
        composable(route = Screen.Menu.route) {
            PortraitWidth {
                MenuScreen(
                    onLogoutClicked = {
                        viewModel.logout()
                        onLogoutClicked()
                    },
                    onNewGameClicked = { navController.navigate(Screen.CreateGame.route) },
                    onJoinGameClicked = { navController.navigate(Screen.JoinGame.route) }
                )
            }
        }
        composable(route = Screen.CreateGame.route) {
            PortraitWidth {
                CreateGameScreen { title, miniGame ->
                    viewModel.onCreateGameClicked(title, miniGame)
                    navController.navigate(Screen.StartingGame.route)
                }
            }
        }
        composable(route = Screen.StartingGame.route) {
            PortraitWidth {
                StartingGameScreen(
                    game = viewModel.game.value,
                    qrCodeImage = qrCodeImage?.asImageBitmap(),
                    onStartGameClicked = {
                        viewModel.onStartGameClicked()
                        navController.popNavigate(Screen.Map.route)
                    }
                )
            }
        }
        composable(route = Screen.JoinGame.route) {
            JoinGameScreen { qrCode ->
                coroutineScope.launch {
                    val gameToJoin = viewModel.getGame(qrCode)
                    if (gameToJoin != null && !hasGameFound) {
                        dataStore.saveHasGameFound(true)
                        viewModel.onGameCodeScanned(qrCode)
                        navController.navigate(Screen.ChooseTeam.route)
                    }
                }
            }
        }
        composable(route = Screen.ChooseTeam.route) {
            PortraitWidth {
                ChooseTeamScreen(
                    dataStore = dataStore,
                    onRedButtonClicked = { viewModel.onTeamButtonClicked(Team.Red) },
                    onGreenButtonClicked = { viewModel.onTeamButtonClicked(Team.Green) },
                    onOkButtonClicked = { viewModel.onTeamOkButtonClicked() }
                )
            }
        }
        composable(route = Screen.Map.route) {
            MapScreen(
                userID = player.userID,
                gameDetails = player.gameDetails ?: GameDetails.initialGameDetails(),
                gameState = viewModel.game.value.gameState,
                flagRadius = viewModel.game.value.flagRadius,
                gameRadius = viewModel.game.value.gameRadius,
                canPlaceFlag = canPlaceFlag,
                safehousePosition = viewModel.game.value.gameState.safehouse.position,
                initialPosition = initialPosition,
                livePosition = livePosition,
                isSafehouseDraggable = isSafehouseDraggable,
                otherPlayers = otherPlayers,
                showBattleButton = if (battleRequestInProgress) EMPTY else showBattleButton,
                canJoinBattle = canJoinBattle,
                showArFlagButton = showArFlagButton,
                lost = player.status == Player.Status.Lost,
                redPlayersCount = viewModel.game.value.redPlayers.filterNot { it.hasLost }.size,
                greenPlayersCount = viewModel.game.value.greenPlayers.filterNot { it.hasLost }.size,
                enterBattleScreen = enterBattleScreen,
                enterGameOverScreen = enterGameOverScreen,
                onEnterBattleScreen = {
                    when (if (multiplayerBattle) BattleMiniGame.TapTheFlag else viewModel.game.value.battleMiniGame) {
                        BattleMiniGame.None -> navController.popNavigate(Screen.BattleWon.route)
                        BattleMiniGame.TapTheFlag -> navController.popNavigate(Screen.Battle.route)
                    }
                },
                onEnterGameOverScreen = { navController.popNavigate(Screen.GameOver.route) },
                onArScannerButtonClicked = onArScannerButtonClicked,
                onSettingFlagsButtonClicked = onSettingFlagsButtonClicked,
                onReadyButtonClicked = { safehousePosition, gameRadius, flagRadius ->
                    viewModel.onReadyButtonClicked(safehousePosition, gameRadius, flagRadius)
                },
                onBattleButtonClicked = { viewModel.onBattleButtonClicked() },
                onSettingsClicked = onSettingsClicked
            )
        }
        composable(route = Screen.Battle.route) {
            LaunchedEffect(battleState, enterBattleScreen) {
                when {
                    !enterBattleScreen -> navController.popNavigate(Screen.Map.route)
                    battleState == BattleState.Over -> navController.popNavigate(Screen.BattleWon.route)
                }
            }
            BattleGameScreen(
                color = if (player.gameDetails?.team == Team.Green) Green else Red,
                winner = battleWinner,
                isPlayerReady = isPlayerReadyToBattle,
                battleStarted = battleState == BattleState.Started,
                countdownSeconds = battleCountdownSeconds,
                playerCount = battlePlayerCount,
                expirySeconds = battleExpirySeconds,
                multiplayer = multiplayerBattle,
                onReadyClicked = { viewModel.readyToBattle(onBattleActionResult) },
                onWinnerFound = { onResult ->
                    if (viewModel.battleWinner.value == EMPTY && viewModel.battleWinnerID.value.isBlank() &&
                        viewModel.battleState.value == BattleState.Started && viewModel.enterBattleScreen.value
                    ) {
                        viewModel.onBattleWinnerFound { accepted ->
                            onResult(accepted)
                            onBattleActionResult(accepted)
                        }
                    } else {
                        onResult(false)
                    }
                }
            )
        }
        composable(route = Screen.BattleWon.route) {
            val hasLost = with(viewModel.game.value) { redPlayers + greenPlayers }
                .any { it.id == player.userID && it.hasLost }
            val isWinner = when {
                // The winner's teammates have won too.
                multiplayerBattle && battleWinnerID.isNotBlank() -> !hasLost
                battleWinnerID.isNotBlank() -> battleWinnerID == player.userID
                battleWinner.isNotBlank() -> battleWinner == player.details.username
                else -> null
            }
            val winnerDisplay = if (!multiplayerBattle && viewModel.game.value.battleMiniGame == BattleMiniGame.None &&
                battleWinnerID.isNotBlank()
            ) {
                if (isWinner == true) player.details.username else
                    battleWinner.ifBlank { context.getString(R.string.battle_opponent) }
            } else battleWinner
            PortraitWidth {
                BattleWonScreen(
                    team = player.gameDetails?.team ?: Team.Unknown,
                    winner = winnerDisplay,
                    playerName = player.details.username,
                    enterBattleScreen = enterBattleScreen,
                    onEnterBattleScreen = { navController.popNavigate(Screen.Map.route) },
                    isWinner = isWinner,
                    expirySeconds = battleExpirySeconds
                ) { viewModel.onLostBattleButtonClicked(onBattleActionResult) }
            }
        }
        composable(route = Screen.GameOver.route) {
            PortraitWidth {
                GameOverScreen(
                    winners = viewModel.game.value.gameState.winners,
                    onOkButtonClicked = {
                        viewModel.onGameOverOkClicked {
                            if (it) navController.popNavigate(Screen.Menu.route)
                        }
                    }
                )
            }
        }
    }
}
