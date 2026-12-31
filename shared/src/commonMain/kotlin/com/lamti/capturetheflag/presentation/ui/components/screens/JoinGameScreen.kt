package com.lamti.capturetheflag.presentation.ui.components.screens

import com.lamti.capturetheflag.presentation.ui.components.composables.common.safePadding
import com.lamti.capturetheflag.platform.QrCodeCamera
import com.lamti.capturetheflag.resources.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.AlertDialog
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lamti.capturetheflag.presentation.ui.components.composables.common.DefaultButton
import com.lamti.capturetheflag.presentation.ui.components.composables.common.InfoTextField
import com.lamti.capturetheflag.presentation.ui.style.Black
import com.lamti.capturetheflag.presentation.ui.style.White
import com.lamti.capturetheflag.utils.EMPTY

@Composable
fun JoinGameScreen(onQrCodeScanned: (String) -> Unit) {
    val openDialog = remember { mutableStateOf(false) }

    QrCodeCamera(modifier = Modifier.fillMaxSize(), onCodeScanned = onQrCodeScanned)
    QrCodeContent(openDialog)
    CustomDialog(
        openDialog = openDialog.value,
        onDismissDialog = { openDialog.value = false },
        onJoinClicked = onQrCodeScanned
    )
}

@Composable
fun QrCodeContent(openDialog: MutableState<Boolean>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safePadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(Res.string.scan_code),
            style = MaterialTheme.typography.h4.copy(
                color = Black,
                fontWeight = FontWeight.Bold
            )
        )
        Image(
            modifier = Modifier.size(140.dp),
            painter = painterResource(Res.drawable.ic_scan),
            contentDescription = stringResource(Res.string.gr_code)
        )
        DefaultButton(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.insert_code_manually),
            textColor = White,
            color = Black,
            onclick = { openDialog.value = true }
        )
    }
}

@Composable
private fun CustomDialog(
    openDialog: Boolean,
    onDismissDialog: () -> Unit,
    onJoinClicked: (String) -> Unit
) {
    var text by remember { mutableStateOf(EMPTY) }

    if (openDialog) {
        AlertDialog(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = MaterialTheme.colors.background,
            onDismissRequest = onDismissDialog,
            title = {
                Text(
                    text = stringResource(Res.string.insert_code_manually),
                    style = MaterialTheme.typography.h6.copy(
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        modifier = Modifier.padding(bottom = 8.dp),
                        text = stringResource(Res.string.insert_game_code),
                        style = MaterialTheme.typography.body1
                    )
                    InfoTextField(
                        text = text,
                        label = stringResource(Res.string.type_code),
                        keyboardOptions = KeyboardOptions.Default.copy(
                            imeAction = ImeAction.Done,
                            keyboardType = KeyboardType.Text
                        ),
                        onValueChange = { text = it }
                    )
                }
            },
            buttons = {
                Column(
                    modifier = Modifier.padding(top = 20.dp),
                    verticalArrangement = Arrangement.SpaceAround,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    DefaultButton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp),
                        text = stringResource(Res.string.join_game),
                        color = MaterialTheme.colors.onBackground,
                        onclick = {
                            if (text.isEmpty()) return@DefaultButton
                            onJoinClicked(text)
                        }
                    )
                    Text(
                        modifier = Modifier
                            .padding(20.dp)
                            .clickable { onDismissDialog() },
                        text = stringResource(Res.string.cancel),
                        style = MaterialTheme.typography.h6.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        )
    }
}
