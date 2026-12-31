package com.lamti.capturetheflag.platform

import android.Manifest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.DragState
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import com.lamti.capturetheflag.data.location.service.hasPermission
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.presentation.ui.DEFAULT_ZOOM_LEVEL
import com.lamti.capturetheflag.presentation.ui.MapStyle
import com.lamti.capturetheflag.presentation.ui.map.MapCamera
import com.lamti.capturetheflag.presentation.ui.map.MapCircle
import com.lamti.capturetheflag.presentation.ui.map.MapMarker
import kotlinx.coroutines.flow.drop
import com.google.android.gms.maps.model.LatLng as GoogleLatLng

@Composable
actual fun GameMap(
    modifier: Modifier,
    camera: MapCamera,
    markers: List<MapMarker>,
    circles: List<MapCircle>,
    isDarkTheme: Boolean,
    onMarkerDragged: (id: String, position: LatLng) -> Unit
) {
    val context = LocalContext.current
    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(camera.target.position.toGoogle(), DEFAULT_ZOOM_LEVEL)
    }
    val properties = remember(isDarkTheme) {
        MapProperties(
            isMyLocationEnabled = context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION),
            mapStyleOptions = MapStyleOptions(if (isDarkTheme) MapStyle.sinCity else MapStyle.cleanGrey)
        )
    }
    val uiSettings = remember {
        MapUiSettings(
            myLocationButtonEnabled = false,
            zoomControlsEnabled = false,
            mapToolbarEnabled = false,
            compassEnabled = false
        )
    }

    LaunchedEffect(camera.target) {
        val position = CameraPosition.fromLatLngZoom(camera.target.position.toGoogle(), DEFAULT_ZOOM_LEVEL)
        if (camera.target.isAnimated) cameraState.animate(CameraUpdateFactory.newCameraPosition(position))
        else cameraState.position = position
    }

    GoogleMap(modifier = modifier, cameraPositionState = cameraState, properties = properties, uiSettings = uiSettings) {
        circles.forEach { circle ->
            key(circle.id) {
                Circle(
                    center = circle.center.toGoogle(),
                    radius = circle.radius,
                    strokeColor = circle.strokeColor,
                    strokeWidth = circle.strokeWidth,
                    fillColor = circle.fillColor
                )
            }
        }
        markers.forEach { marker -> key(marker.id) { GameMarker(marker, onMarkerDragged) } }
    }
}

@Composable
private fun GameMarker(marker: MapMarker, onDragged: (id: String, position: LatLng) -> Unit) {
    val currentOnDragged by rememberUpdatedState(onDragged)
    val state = remember { MarkerState(marker.position.toGoogle()) }
    val icon = remember(marker.icon) { BitmapDescriptorFactory.fromBitmap(marker.icon.asAndroidBitmap()) }

    // Under the player's finger, the marker is ahead of the position that comes back.
    LaunchedEffect(marker.position) { if (state.dragState != DragState.DRAG) state.position = marker.position.toGoogle() }
    if (marker.isDraggable) LaunchedEffect(Unit) {
        snapshotFlow { state.position }.drop(1).collect {
            currentOnDragged(marker.id, LatLng(it.latitude, it.longitude))
        }
    }
    Marker(state = state, title = marker.title, icon = icon, draggable = marker.isDraggable)
}

private fun LatLng.toGoogle() = GoogleLatLng(latitude, longitude)
