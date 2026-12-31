package com.lamti.capturetheflag.presentation.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.lamti.capturetheflag.domain.LatLng
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

data class MapMarker(
    val id: String,
    val position: LatLng,
    val title: String,
    val icon: ImageBitmap,
    val isDraggable: Boolean = false
)

data class MapCircle(
    val id: String,
    val center: LatLng,
    val radius: Double,
    val strokeColor: Color,
    val fillColor: Color = Color.Transparent,
    val strokeWidth: Float = 4f
)

/** Where the map has to look at. The player can move it away at any time. */
@Stable
class MapCamera(initialPosition: LatLng) {

    data class Target(val position: LatLng, val isAnimated: Boolean, val request: Int)

    var target by mutableStateOf(Target(initialPosition, isAnimated = false, request = 0))
        private set

    fun moveTo(position: LatLng, isAnimated: Boolean) {
        target = Target(position, isAnimated, target.request + 1)
    }
}

/** An icon as an image, which is what the maps of both platforms take. */
@Composable
fun rememberMarkerIcon(icon: DrawableResource, tint: Color): ImageBitmap {
    val painter = painterResource(icon)
    val density = LocalDensity.current
    return remember(painter, tint, density) {
        val side = with(density) { MARKER_SIZE.roundToPx() }
        val image = ImageBitmap(side, side)
        val size = Size(side.toFloat(), side.toFloat())
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), size) {
            with(painter) { draw(size, colorFilter = ColorFilter.tint(tint)) }
        }
        image
    }
}

private val MARKER_SIZE = 32.dp
