package com.lamti.capturetheflag.presentation.ui.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.BottomSheetScaffold
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Switch
import androidx.compose.material.Text
import androidx.compose.material.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.compose.rememberNavController
import com.lamti.capturetheflag.SplashScreen
import com.lamti.capturetheflag.domain.player.GameDetails
import com.lamti.capturetheflag.platform.SoundPlayer
import com.lamti.capturetheflag.platform.Toaster
import com.lamti.capturetheflag.platform.rememberLocationAccess
import com.lamti.capturetheflag.presentation.ui.DatastoreHelper
import com.lamti.capturetheflag.presentation.ui.activity.MainViewModel
import com.lamti.capturetheflag.presentation.ui.components.composables.common.ConfirmationDialog
import com.lamti.capturetheflag.presentation.ui.components.composables.common.DefaultButton
import com.lamti.capturetheflag.presentation.ui.components.composables.common.safePadding
import com.lamti.capturetheflag.presentation.ui.components.navigation.GameNavigation
import com.lamti.capturetheflag.presentation.ui.components.navigation.Screen
import com.lamti.capturetheflag.presentation.ui.fragments.maps.MapViewModel
import com.lamti.capturetheflag.presentation.ui.popNavigate
import com.lamti.capturetheflag.presentation.ui.style.Blue900
import com.lamti.capturetheflag.presentation.ui.style.Red
import com.lamti.capturetheflag.presentation.ui.style.White
import com.lamti.capturetheflag.resources.Res
import com.lamti.capturetheflag.resources.are_you_sure
import com.lamti.capturetheflag.resources.battle_action_failed
import com.lamti.capturetheflag.resources.enable_gps
import com.lamti.capturetheflag.resources.intro_logo
import com.lamti.capturetheflag.resources.multiplayer_battles
import com.lamti.capturetheflag.resources.multiplayer_battles_description
import com.lamti.capturetheflag.resources.quit_game
import com.lamti.capturetheflag.resources.refresh
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** The app of a logged in player: the game, or a request for the location that it needs. */
@Composable
fun GameRoot(mainViewModel: MainViewModel) {
    var isLocationOn by remember { mutableStateOf(false) }
    val locationAccess = rememberLocationAccess(
        onGranted = {
            mainViewModel.onPermissionsGranted()
            isLocationOn = true
        }
    )

    // The player may turn it off, or back on, while the app is behind another one.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { isLocationOn = locationAccess.isLocationOn() }
    LaunchedEffect(isLocationOn) {
        // One request at a time, and the location goes first.
        when {
            isLocationOn -> locationAccess.requestNotifications()
            locationAccess.isLocationOn() -> isLocationOn = true
            else -> locationAccess.request(canOpenSettings = false)
        }
    }

    if (isLocationOn) Game(mainViewModel)
    else NoLocationScreen(onRefreshClicked = { if (locationAccess.isLocationOn()) isLocationOn = true else locationAccess.request(canOpenSettings = true) })
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
private fun Game(mainViewModel: MainViewModel, viewModel: MapViewModel = koinViewModel()) {
    val toaster: Toaster = koinInject()
    val soundPlayer: SoundPlayer = koinInject()
    val dataStore: DatastoreHelper = koinInject()
    val navController = rememberNavController()
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetScaffoldState()
    var showConfirmationDialog by remember { mutableStateOf(false) }
    val isLoading by viewModel.stayInSplashScreen.collectAsState()
    var hasWaited by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.start()
        // Without a connection the player may never load.
        delay(10_000)
        hasWaited = true
    }
    if (isLoading && !hasWaited) {
        SplashScreen()
        return
    }

    BottomSheetScaffold(
        sheetContent = { SheetContent(viewModel, toaster, onQuitGameClicked = { showConfirmationDialog = true }) },
        scaffoldState = sheetState,
        sheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        sheetBackgroundColor = MaterialTheme.colors.background,
        sheetPeekHeight = 0.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GameNavigation(
                viewModel = viewModel,
                navController = navController,
                coroutineScope = coroutineScope,
                dataStore = dataStore,
                toaster = toaster,
                soundPlayer = soundPlayer,
                onLoggedOut = { mainViewModel.onLoggedOut() },
                onSettingsClicked = {
                    coroutineScope.launch {
                        with(sheetState.bottomSheetState) { if (isCollapsed) expand() else collapse() }
                    }
                }
            )
            ConfirmationDialog(
                title = stringResource(Res.string.quit_game),
                description = stringResource(Res.string.are_you_sure),
                showDialog = showConfirmationDialog,
                onNegativeDialogClicked = { showConfirmationDialog = false },
                onPositiveButtonClicked = {
                    coroutineScope.launch { sheetState.bottomSheetState.collapse() }
                    showConfirmationDialog = false
                    viewModel.onGameOverOkClicked { if (it) navController.popNavigate(Screen.Menu.route) }
                }
            )
        }
    }
}

@Composable
private fun SheetContent(viewModel: MapViewModel, toaster: Toaster, onQuitGameClicked: () -> Unit) {
    val player by viewModel.player.collectAsState()
    val game by viewModel.game.collectAsState()
    val actionFailed = stringResource(Res.string.battle_action_failed)

    Column(
        modifier = Modifier.fillMaxWidth().safePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            painter = painterResource(Res.drawable.intro_logo),
            contentDescription = "intro image"
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(Res.string.multiplayer_battles))
            Switch(
                checked = game.multiplayerBattles,
                enabled = game.gameID.isNotBlank() && player.gameDetails?.rank == GameDetails.Rank.Captain,
                onCheckedChange = { enabled ->
                    viewModel.setMultiplayerBattles(enabled) { accepted -> if (!accepted) toaster.show(actionFailed) }
                }
            )
        }
        Text(
            text = stringResource(Res.string.multiplayer_battles_description),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            style = MaterialTheme.typography.caption
        )
        DefaultButton(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            text = stringResource(Res.string.quit_game),
            textColor = White,
            color = Red,
            onclick = onQuitGameClicked
        )
    }
}

@Composable
private fun NoLocationScreen(onRefreshClicked: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(Blue900).safePadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Text(
            text = stringResource(Res.string.enable_gps),
            color = White,
            fontSize = 30.sp,
            textAlign = TextAlign.Center
        )
        DefaultButton(text = stringResource(Res.string.refresh), color = White, textColor = Blue900, onclick = onRefreshClicked)
    }
}
