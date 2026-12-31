package com.lamti.capturetheflag.presentation.ui.login.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lamti.capturetheflag.data.authentication.SocialProvider
import com.lamti.capturetheflag.presentation.ui.components.composables.common.RoundedIcon
import com.lamti.capturetheflag.resources.Res
import com.lamti.capturetheflag.resources.ic_apple_logo
import com.lamti.capturetheflag.resources.ic_google_logo
import com.lamti.capturetheflag.resources.or_sign_up_with
import org.jetbrains.compose.resources.stringResource

/** Shows nothing until the login with other services is set up. */
@Composable
fun SocialLoginButtons(providers: List<SocialProvider>, onClick: (SocialProvider) -> Unit) {
    if (providers.isEmpty()) return
    OrSignUpRow()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        providers.forEach { provider ->
            RoundedIcon(
                modifier = Modifier.semantics {
                    role = Role.Button
                    contentDescription = provider.name
                },
                icon = when (provider) {
                    SocialProvider.Google -> Res.drawable.ic_google_logo
                    SocialProvider.Apple -> Res.drawable.ic_apple_logo
                },
                onClick = { onClick(provider) }
            )
        }
    }
}

@Composable
private fun OrSignUpRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .height(3.dp)
                .padding(start = 16.dp, end = 16.dp)
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colors.background,
                            MaterialTheme.colors.primary
                        )
                    )
                )
        )
        Text(
            text = stringResource(Res.string.or_sign_up_with),
            style = MaterialTheme.typography.body2.copy(color = MaterialTheme.colors.onSurface, fontSize = 12.sp)
        )
        Box(
            modifier = Modifier
                .height(3.dp)
                .padding(start = 16.dp, end = 16.dp)
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colors.primary,
                            MaterialTheme.colors.background
                        )
                    )
                )
        )
    }
}
