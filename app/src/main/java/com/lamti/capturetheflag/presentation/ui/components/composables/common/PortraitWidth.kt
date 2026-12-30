package com.lamti.capturetheflag.presentation.ui.components.composables.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

val MaxContentWidth = 600.dp

/**
 * Keeps a screen that is made for portrait in a centered column. Large screens ignore the app's
 * portrait orientation, so there it would be stretched. Phones are narrower than the limit.
 */
@Composable
fun PortraitWidth(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxHeight()
        ) {
            content()
        }
    }
}
