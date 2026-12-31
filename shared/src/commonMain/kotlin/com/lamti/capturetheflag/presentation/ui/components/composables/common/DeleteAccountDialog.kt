package com.lamti.capturetheflag.presentation.ui.components.composables.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.AlertDialog
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lamti.capturetheflag.resources.Res
import com.lamti.capturetheflag.resources.cancel
import com.lamti.capturetheflag.resources.delete_account
import com.lamti.capturetheflag.resources.delete_account_description
import com.lamti.capturetheflag.resources.delete_social_account_description
import com.lamti.capturetheflag.resources.deleting_account
import com.lamti.capturetheflag.resources.password
import com.lamti.capturetheflag.utils.EMPTY
import org.jetbrains.compose.resources.stringResource

/** Asks for the password, if the account has one, because it can't come back. */
@Composable
fun DeleteAccountDialog(
    hasPassword: Boolean,
    isDeleting: Boolean,
    error: String,
    onPasswordChanged: () -> Unit,
    onDismiss: () -> Unit,
    onDeleteClicked: (password: String) -> Unit
) {
    var password by remember { mutableStateOf(EMPTY) }

    AlertDialog(
        backgroundColor = MaterialTheme.colors.background,
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = {
            Text(
                text = stringResource(Res.string.delete_account),
                style = MaterialTheme.typography.h5.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(
                        if (hasPassword) Res.string.delete_account_description else Res.string.delete_social_account_description
                    ),
                    style = MaterialTheme.typography.body1
                )
                if (hasPassword) PasswordTextField(
                    modifier = Modifier.padding(top = 12.dp),
                    text = password,
                    error = error,
                    label = stringResource(Res.string.password),
                    onValueChange = {
                        password = it.trim()
                        onPasswordChanged()
                    }
                ) else if (error.isNotEmpty()) Text(
                    modifier = Modifier.padding(top = 12.dp),
                    text = error,
                    style = MaterialTheme.typography.body2.copy(color = MaterialTheme.colors.error)
                )
            }
        },
        confirmButton = {
            val canDelete = (password.isNotEmpty() || !hasPassword) && !isDeleting
            TextButton(enabled = canDelete, onClick = { onDeleteClicked(password) }) {
                Text(
                    text = stringResource(if (isDeleting) Res.string.deleting_account else Res.string.delete_account),
                    color = MaterialTheme.colors.error.copy(alpha = if (canDelete) 1f else 0.4f)
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !isDeleting, onClick = onDismiss) {
                Text(text = stringResource(Res.string.cancel), color = MaterialTheme.colors.onBackground)
            }
        }
    )
}
