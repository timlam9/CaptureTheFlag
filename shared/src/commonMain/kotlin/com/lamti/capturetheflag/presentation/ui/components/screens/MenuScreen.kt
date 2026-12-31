package com.lamti.capturetheflag.presentation.ui.components.screens

import com.lamti.capturetheflag.resources.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lamti.capturetheflag.presentation.ui.components.composables.common.DefaultButton
import com.lamti.capturetheflag.presentation.ui.components.composables.common.OutlinedButton
import com.lamti.capturetheflag.presentation.ui.style.White

@Composable
fun MenuScreen(
    onLogoutClicked: () -> Unit,
    onNewGameClicked: () -> Unit,
    onJoinGameClicked: () -> Unit,
    onDeleteAccountClicked: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceAround
    ) {
        Box(
            modifier = Modifier
                .weight(2f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8))
                .background(color = MaterialTheme.colors.primary),
            contentAlignment = Alignment.Center
        ) {
            IconButton(
                modifier = Modifier
                    .size(52.dp)
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                onClick = onLogoutClicked
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = null,
                    tint = White
                )
            }
            Image(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(30.dp),
                painter = painterResource(Res.drawable.intro_logo),
                contentDescription = "intro image"
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(Res.string.capture_the_flag),
                style = MaterialTheme.typography.h4.copy(
                    color = MaterialTheme.colors.onBackground,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = stringResource(Res.string.play_ultimate_game),
                style = MaterialTheme.typography.body2
            )
        }
        JoinGameButton {
            onJoinGameClicked()
        }
        NewGameButton(
            modifier = Modifier
                .padding(top = 16.dp)
        ) {
            onNewGameClicked()
        }
        TextButton(onClick = onDeleteAccountClicked) {
            Text(
                text = stringResource(Res.string.delete_account),
                style = MaterialTheme.typography.body2.copy(color = MaterialTheme.colors.error)
            )
        }
    }
}

@Composable
private fun JoinGameButton(modifier: Modifier = Modifier, onAvailableGamesClicked: () -> Unit) {
    DefaultButton(
        modifier = modifier.fillMaxWidth(),
        text = stringResource(Res.string.join_game),
        color = MaterialTheme.colors.primary
    ) {
        onAvailableGamesClicked()
    }
}

@Composable
private fun NewGameButton(modifier: Modifier = Modifier, onNewGameClicked: () -> Unit) {
    OutlinedButton(
        modifier = modifier.fillMaxWidth(),
        text = stringResource(Res.string.new_game)
    ) {
        onNewGameClicked()
    }
}
