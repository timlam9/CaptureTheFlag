package com.lamti.capturetheflag.presentation.ui.components.navigation

import com.lamti.capturetheflag.domain.player.AccountDeletion
import com.lamti.capturetheflag.presentation.ui.components.composables.common.DeleteAccountDialog
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import com.lamti.capturetheflag.presentation.ui.components.composables.common.safePadding
import com.lamti.capturetheflag.presentation.ui.ar.ArScreen
import com.lamti.capturetheflag.presentation.ui.fragments.ar.ArMode
import com.lamti.capturetheflag.platform.Toaster
import com.lamti.capturetheflag.platform.SoundPlayer
import com.lamti.capturetheflag.platform.Sound
import com.lamti.capturetheflag.resources.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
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
import com.lamti.capturetheflag.presentation.ui.popNavigate
import com.lamti.capturetheflag.presentation.ui.style.Green
import com.lamti.capturetheflag.presentation.ui.style.Red
import com.lamti.capturetheflag.utils.EMPTY
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun GameNavigation(
    viewModel: MapViewModel,
    navController: NavHostController,
    coroutineScope: CoroutineScope,
    dataStore: DatastoreHelper,
    toaster: Toaster,
    soundPlayer: SoundPlayer,
    onLoggedOut: () -> Unit,
    onSettingsClicked: () -> Unit
) {
    val game by viewModel.game.collectAsState()
    val qrCode by viewModel.qrCode.collectAsState()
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
    val multiplayerBattle = game.battles.firstOrNull { battle ->
        battle.players.any { it.id == player.userID }
    }?.multiplayer == true
    val isPlayerReadyToBattle by viewModel.isPlayerReadyToBattle.collectAsState()
    val enterGameOverScreen by viewModel.enterGameOverScreen.collectAsState()
    val battleActionFailed = stringResource(Res.string.battle_action_failed)
    val battleRequestFailedMessage = stringResource(Res.string.battle_request_failed)
    val opponentText = stringResource(Res.string.battle_opponent)
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsState()
    val accountDeleted = stringResource(Res.string.account_deleted)
    val wrongPassword = stringResource(Res.string.wrong_password)
    val wrongAccount = stringResource(Res.string.wrong_account)
    val deletionFailed = stringResource(Res.string.delete_account_failed)
    var isDeletionOpen by remember { mutableStateOf(false) }
    var deletionError by remember { mutableStateOf("") }
    var isJoining by remember { mutableStateOf(false) }

    val onBattleActionResult: (Boolean) -> Unit = { accepted ->
        if (!accepted) toaster.show(battleActionFailed)
    }

    LaunchedEffect(battleRequestFailed) {
        if (battleRequestFailed) {
            toaster.show(battleRequestFailedMessage)
            viewModel.clearBattleRequestFailure()
        }
    }
    LaunchedEffect(key1 = true) { dataStore.saveHasGameFound(false) }
    LaunchedEffect(key1 = showBattleButton) {
        if (showBattleButton.isNotEmpty()) {
            soundPlayer.play(Sound.BattleFound)
        }
    }
    val hasGameFound by dataStore.hasGameFound.collectAsState(initial = false)

    NavHost(
        navController = navController,
        startDestination = initialScreen.route,
    ) {
        composable(route = Screen.Menu.route) {
            PortraitWidth(Modifier.safePadding()) {
                MenuScreen(
                    onLogoutClicked = { viewModel.logout(onLoggedOut) },
                    onNewGameClicked = { navController.navigate(Screen.CreateGame.route) },
                    onJoinGameClicked = { navController.navigate(Screen.JoinGame.route) },
                    onDeleteAccountClicked = { isDeletionOpen = true }
                )
                if (isDeletionOpen) DeleteAccountDialog(
                    hasPassword = remember { viewModel.hasPassword() },
                    isDeleting = isDeletingAccount,
                    error = deletionError,
                    onPasswordChanged = { deletionError = "" },
                    onDismiss = {
                        isDeletionOpen = false
                        deletionError = ""
                    },
                    onDeleteClicked = { password ->
                        deletionError = ""
                        viewModel.deleteAccount(password) { result ->
                            when (result) {
                                AccountDeletion.Deleted -> {
                                    isDeletionOpen = false
                                    toaster.show(accountDeleted)
                                    onLoggedOut()
                                }
                                AccountDeletion.WrongPassword -> deletionError = wrongPassword
                                AccountDeletion.WrongAccount -> deletionError = wrongAccount
                                AccountDeletion.Cancelled -> Unit
                                AccountDeletion.Failed -> deletionError = deletionFailed
                            }
                        }
                    }
                )
            }
        }
        composable(route = Screen.CreateGame.route) {
            PortraitWidth(Modifier.safePadding()) {
                CreateGameScreen { title, miniGame ->
                    viewModel.onCreateGameClicked(title, miniGame)
                    navController.navigate(Screen.StartingGame.route)
                }
            }
        }
        composable(route = Screen.StartingGame.route) {
            PortraitWidth {
                StartingGameScreen(
                    game = game,
                    qrCodeImage = qrCode,
                    onStartGameClicked = {
                        viewModel.onStartGameClicked()
                        navController.popNavigate(Screen.Map.route)
                    }
                )
            }
        }
        composable(route = Screen.JoinGame.route) {
            JoinGameScreen { gameCode ->
                // The camera reads the same code many times.
                if (!isJoining) coroutineScope.launch {
                    isJoining = true
                    val gameToJoin = viewModel.getGame(gameCode)
                    if (gameToJoin != null && !hasGameFound) {
                        dataStore.saveHasGameFound(true)
                        viewModel.onGameCodeScanned(gameCode)
                        navController.navigate(Screen.ChooseTeam.route)
                    }
                    isJoining = false
                }
            }
        }
        composable(route = Screen.ChooseTeam.route) {
            PortraitWidth(Modifier.safePadding()) {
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
                gameState = game.gameState,
                flagRadius = game.flagRadius,
                gameRadius = game.gameRadius,
                canPlaceFlag = canPlaceFlag,
                initialPosition = initialPosition,
                livePosition = livePosition,
                isSafehouseDraggable = isSafehouseDraggable,
                otherPlayers = otherPlayers,
                showBattleButton = if (battleRequestInProgress) EMPTY else showBattleButton,
                canJoinBattle = canJoinBattle,
                showArFlagButton = showArFlagButton,
                lost = player.status == Player.Status.Lost,
                redPlayersCount = game.redPlayers.filterNot { it.hasLost }.size,
                greenPlayersCount = game.greenPlayers.filterNot { it.hasLost }.size,
                enterBattleScreen = enterBattleScreen,
                enterGameOverScreen = enterGameOverScreen,
                onEnterBattleScreen = {
                    when (if (multiplayerBattle) BattleMiniGame.TapTheFlag else game.battleMiniGame) {
                        BattleMiniGame.None -> navController.popNavigate(Screen.BattleWon.route)
                        BattleMiniGame.TapTheFlag -> navController.popNavigate(Screen.Battle.route)
                    }
                },
                onEnterGameOverScreen = { navController.popNavigate(Screen.GameOver.route) },
                onArScannerButtonClicked = {
                    viewModel.onFindFlagClicked(
                        onCamera = { navController.navigate(Screen.FindFlag.route) { launchSingleTop = true } },
                        onResult = { toaster.show(if (it) "AR is not supported. So the flag is just yours!" else battleActionFailed) }
                    )
                },
                onSettingFlagsButtonClicked = {
                    viewModel.onPlaceFlagClicked(
                        onCamera = { navController.navigate(Screen.PlaceFlag.route) { launchSingleTop = true } },
                        onResult = { toaster.show(if (it) "AR is not supported. Your flag was placed where you stand." else "Your flag was not placed. Please try again.") }
                    )
                },
                onReadyButtonClicked = { safehousePosition, gameRadius, flagRadius ->
                    viewModel.onReadyButtonClicked(safehousePosition, gameRadius, flagRadius)
                },
                onBattleButtonClicked = { viewModel.onBattleButtonClicked() },
                onSettingsClicked = onSettingsClicked
            )
        }
        composable(route = Screen.PlaceFlag.route) {
            ArScreen(mode = ArMode.Placer, onDone = { navController.popBackStack(Screen.PlaceFlag.route, inclusive = true) })
        }
        composable(route = Screen.FindFlag.route) {
            ArScreen(mode = ArMode.Scanner, onDone = { navController.popBackStack(Screen.FindFlag.route, inclusive = true) })
        }
        composable(route = Screen.Battle.route) {
            LaunchedEffect(battleState, enterBattleScreen) {
                when {
                    !enterBattleScreen -> navController.popNavigate(Screen.Map.route)
                    battleState == BattleState.Over -> navController.popNavigate(Screen.BattleWon.route)
                }
            }
            BattleGameScreen(
                modifier = Modifier.safePadding(),
                soundPlayer = soundPlayer,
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
            val hasLost = with(game) { redPlayers + greenPlayers }
                .any { it.id == player.userID && it.hasLost }
            val isWinner = when {
                // The winner's teammates have won too.
                multiplayerBattle && battleWinnerID.isNotBlank() -> !hasLost
                battleWinnerID.isNotBlank() -> battleWinnerID == player.userID
                battleWinner.isNotBlank() -> battleWinner == player.details.username
                else -> null
            }
            val winnerDisplay = if (!multiplayerBattle && game.battleMiniGame == BattleMiniGame.None &&
                battleWinnerID.isNotBlank()
            ) {
                if (isWinner == true) player.details.username else
                    battleWinner.ifBlank { opponentText }
            } else battleWinner
            PortraitWidth(Modifier.safePadding()) {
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
            PortraitWidth(Modifier.safePadding()) {
                GameOverScreen(
                    winners = game.gameState.winners,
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
