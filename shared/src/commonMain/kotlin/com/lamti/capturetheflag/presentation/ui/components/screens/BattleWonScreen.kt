package com.lamti.capturetheflag.presentation.ui.components.screens

import com.lamti.capturetheflag.resources.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.presentation.ui.components.composables.common.DefaultButton
import com.lamti.capturetheflag.presentation.ui.style.Black
import com.lamti.capturetheflag.presentation.ui.style.Green
import com.lamti.capturetheflag.presentation.ui.style.Red

@Composable
fun BattleWonScreen(
    team: Team,
    winner: String,
    playerName: String,
    enterBattleScreen: Boolean,
    onEnterBattleScreen: () -> Unit,
    isWinner: Boolean? = null,
    expirySeconds: Int? = null,
    onLostButtonClicked: () -> Unit
) {
    if (!enterBattleScreen) {
        LaunchedEffect(key1 = enterBattleScreen) {
            onEnterBattleScreen()
        }
    }
    val playerWon = isWinner ?: (winner.isNotBlank() && winner == playerName)
    val teamColor: Color = remember(team) {
        when (team) {
            Team.Red -> Red
            Team.Green -> Green
            Team.Unknown -> Black
        }
    }
    val teamImage = remember(team) {
        when (team) {
            Team.Red -> Res.drawable.red_battle_image
            Team.Green -> Res.drawable.green_battle_image
            Team.Unknown -> Res.drawable.red_battle_image
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(Res.string.battle),
            style = MaterialTheme.typography.h4.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            modifier = Modifier.offset(y = (-120).dp),
            text = when {
                winner.isNotBlank() -> stringResource(Res.string.battle_winner, winner)
                isWinner == true -> stringResource(Res.string.battle_won)
                isWinner == false -> stringResource(Res.string.battle_lost)
                else -> stringResource(Res.string.fight_for_your_team)
            },
            style = MaterialTheme.typography.h5.copy(
                color = teamColor,
                fontWeight = FontWeight.Bold
            )
        )
        Image(
            modifier = Modifier
                .fillMaxWidth()
                .scale(1.4f)
                .offset(y = (-30).dp),
            painter = painterResource(teamImage),
            contentDescription = stringResource(Res.string.gr_code)
        )
        if (expirySeconds != null) Text(stringResource(Res.string.battle_expires, expirySeconds))
        DefaultButton(
            modifier = Modifier
                .height(60.dp)
                .fillMaxWidth(),
            text = if (playerWon) stringResource(Res.string.back_to_map) else stringResource(Res.string.i_lost),
        ) {
            onLostButtonClicked()
        }
    }
}
