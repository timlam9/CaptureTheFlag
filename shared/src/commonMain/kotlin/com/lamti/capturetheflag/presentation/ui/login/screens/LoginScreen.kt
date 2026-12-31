package com.lamti.capturetheflag.presentation.ui.login.screens

import com.lamti.capturetheflag.resources.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lamti.capturetheflag.presentation.ui.components.composables.common.DefaultButton
import com.lamti.capturetheflag.presentation.ui.components.composables.common.InfoTextField
import com.lamti.capturetheflag.presentation.ui.components.composables.common.PasswordTextField
import com.lamti.capturetheflag.presentation.ui.login.components.LoginData
import com.lamti.capturetheflag.presentation.ui.login.components.SocialLoginButtons
import com.lamti.capturetheflag.data.authentication.SocialProvider
import com.lamti.capturetheflag.utils.EMPTY

@Composable
fun LoginScreen(
    isLoading: Boolean,
    socialProviders: List<SocialProvider>,
    onSocialLoginClicked: (SocialProvider) -> Unit,
    onSignInClicked: (LoginData) -> Unit
) {
    var email by rememberSaveable { mutableStateOf(EMPTY) }
    var password by remember { mutableStateOf(EMPTY) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TitleAndDescription()
        InfoTextField(
            modifier = Modifier.padding(top = 20.dp),
            text = email,
            keyboardOptions = KeyboardOptions.Default.copy(
                imeAction = ImeAction.Next,
                keyboardType = KeyboardType.Email
            ),
            label = stringResource(Res.string.email),
            onValueChange = { email = it.trimEnd() },
            leadingIcon = Icons.Default.Email
        )
        PasswordTextField(
            modifier = Modifier.padding(top = 12.dp),
            text = password,
            label = stringResource(Res.string.password),
            onValueChange = { password = it.trim() }
        )
        ForgotPassword(modifier = Modifier.align(Alignment.End))
        SingInButton(
            onSignInClicked = onSignInClicked,
            email = email,
            password = password
        )
        SocialLoginButtons(socialProviders, onSocialLoginClicked)
        Loading(isLoading)
    }
}

@Composable
private fun TitleAndDescription() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(Res.string.welcome_back),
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
}

@Composable
private fun ForgotPassword(modifier: Modifier = Modifier) {
    Text(
        modifier = modifier.padding(top = 12.dp),
        text = stringResource(Res.string.forgot_password),
        style = MaterialTheme.typography.body2.copy(color = MaterialTheme.colors.onSurface, fontWeight = FontWeight.Bold)
    )
}

@Composable
private fun SingInButton(
    onSignInClicked: (LoginData) -> Unit,
    email: String,
    password: String
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    DefaultButton(
        modifier = Modifier
            .padding(top = 24.dp)
            .fillMaxWidth(),
        text = stringResource(Res.string.sign_in),
        textColor = MaterialTheme.colors.background,
        color = MaterialTheme.colors.primary,
        cornerSize = CornerSize(20),
        onclick = {
            keyboardController?.hide()
            onSignInClicked(
                LoginData(
                    email = email,
                    password = password
                )
            )
        },
    )
}

@Composable
private fun ColumnScope.Loading(isLoading: Boolean) {
    AnimatedVisibility(visible = isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    }
}
