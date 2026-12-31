package com.lamti.capturetheflag.presentation.ui.components.composables.common

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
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
fun PortraitWidth(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxHeight()
        ) {
            content()
        }
    }
}

/** Keeps the content out of the system bars and the camera's cutout. Android hides its bars in the game. */
@Composable
fun Modifier.safePadding(
    sides: WindowInsetsSides = WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical
): Modifier = windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(sides))
