package com.lamti.capturetheflag.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.presentation.ui.map.MapCamera
import com.lamti.capturetheflag.presentation.ui.map.MapCircle
import com.lamti.capturetheflag.presentation.ui.map.MapMarker
import kotlinx.cinterop.useContents
import org.jetbrains.skia.Image
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.MapKit.MKAnnotationProtocol
import platform.MapKit.MKAnnotationView
import platform.MapKit.MKAnnotationViewDragState
import platform.MapKit.MKAnnotationViewDragStateCanceling
import platform.MapKit.MKAnnotationViewDragStateDragging
import platform.MapKit.MKAnnotationViewDragStateEnding
import platform.MapKit.MKAnnotationViewDragStateNone
import platform.MapKit.MKAnnotationViewDragStateStarting
import platform.MapKit.MKCircle
import platform.MapKit.MKCircleRenderer
import platform.MapKit.MKCoordinateRegionMakeWithDistance
import platform.MapKit.MKMapView
import platform.MapKit.MKMapViewDelegateProtocol
import platform.MapKit.MKOverlayProtocol
import platform.MapKit.MKOverlayRenderer
import platform.MapKit.MKPointAnnotation
import platform.MapKit.MKPointOfInterestFilter
import platform.MapKit.addOverlay
import platform.MapKit.removeOverlay
import platform.UIKit.UIColor
import platform.UIKit.UIImage
import platform.UIKit.UIUserInterfaceStyle
import platform.darwin.NSObject

/** About as much as Google Maps shows on Android with the default zoom. */
private const val VISIBLE_METERS = 735.0

@Composable
actual fun GameMap(
    modifier: Modifier,
    camera: MapCamera,
    markers: List<MapMarker>,
    circles: List<MapCircle>,
    isDarkTheme: Boolean,
    onMarkerDragged: (id: String, position: LatLng) -> Unit
) {
    val currentOnMarkerDragged by rememberUpdatedState(onMarkerDragged)
    val density = LocalDensity.current.density
    val map = remember { GameMapController(density.toDouble()) { id, position -> currentOnMarkerDragged(id, position) } }

    LaunchedEffect(camera.target) { map.moveTo(camera.target) }
    UIKitView(
        modifier = modifier,
        factory = { map.view },
        update = {
            map.setDarkTheme(isDarkTheme)
            map.showCircles(circles)
            map.showMarkers(markers)
        },
        onRelease = { map.close() },
        properties = UIKitInteropProperties(interactionMode = UIKitInteropInteractionMode.NonCooperative)
    )
}

private class GameMapController(
    private val density: Double,
    private val onDragged: (id: String, position: LatLng) -> Unit
) : NSObject(), MKMapViewDelegateProtocol {

    private class Annotation(val markerID: String) : MKPointAnnotation()

    private val annotations = mutableMapOf<String, Annotation>()
    private val overlays = mutableMapOf<String, Pair<MapCircle, MKCircle>>()
    private var markers = emptyMap<String, MapMarker>()
    private val images = mutableMapOf<ImageBitmap, UIImage>()

    val view = MKMapView().also {
        it.delegate = this
        it.showsUserLocation = true
        it.showsCompass = false
        it.pointOfInterestFilter = MKPointOfInterestFilter.filterExcludingAllCategories()
    }

    /**
     * Takes the map out of Compose's view. That one is destroyed in two steps, and between them the app
     * crashes if VoiceOver asks the map for its place on the screen.
     */
    fun close() {
        view.delegate = null
        view.showsUserLocation = false
        view.removeFromSuperview()
    }

    fun moveTo(target: MapCamera.Target) = view.setRegion(
        MKCoordinateRegionMakeWithDistance(target.position.toCoordinate(), VISIBLE_METERS, VISIBLE_METERS),
        animated = target.isAnimated
    )

    fun setDarkTheme(isDark: Boolean) {
        view.overrideUserInterfaceStyle =
            if (isDark) UIUserInterfaceStyle.UIUserInterfaceStyleDark else UIUserInterfaceStyle.UIUserInterfaceStyleLight
    }

    /** A circle of the map can't change, so a new one takes its place. */
    fun showCircles(circles: List<MapCircle>) {
        val shown = circles.associateBy { it.id }
        overlays.filter { (id, overlay) -> shown[id] != overlay.first }.forEach { (id, overlay) ->
            view.removeOverlay(overlay.second)
            overlays.remove(id)
        }
        circles.filter { it.id !in overlays }.forEach {
            val overlay = MKCircle.circleWithCenterCoordinate(it.center.toCoordinate(), radius = it.radius)
            overlays[it.id] = it to overlay
            view.addOverlay(overlay)
        }
    }

    fun showMarkers(new: List<MapMarker>) {
        val old = markers
        markers = new.associateBy { it.id }
        (annotations.keys - markers.keys).forEach { view.removeAnnotation(annotations.remove(it)!!) }
        new.forEach { marker ->
            val annotation = annotations[marker.id]
            if (annotation == null) {
                annotations[marker.id] = Annotation(marker.id).also {
                    it.setCoordinate(marker.position.toCoordinate())
                    it.setTitle(marker.title)
                    view.addAnnotation(it)
                }
            } else if (old[marker.id] != marker) {
                annotation.setCoordinate(marker.position.toCoordinate())
                annotation.setTitle(marker.title)
                view.viewForAnnotation(annotation)?.show(marker)
            }
            // iOS drags only a selected marker.
            if (marker.isDraggable && old[marker.id]?.isDraggable != true) {
                annotations[marker.id]?.let { view.selectAnnotation(it, animated = false) }
            }
        }
    }

    override fun mapView(mapView: MKMapView, viewForAnnotation: MKAnnotationProtocol): MKAnnotationView? {
        val marker = markers[(viewForAnnotation as? Annotation)?.markerID] ?: return null
        return MKAnnotationView(viewForAnnotation, reuseIdentifier = null).apply {
            canShowCallout = true
            show(marker)
        }
    }

    override fun mapView(mapView: MKMapView, rendererForOverlay: MKOverlayProtocol): MKOverlayRenderer {
        val circle = overlays.values.firstOrNull { it.second == rendererForOverlay }
            ?: return MKOverlayRenderer(rendererForOverlay)
        return MKCircleRenderer(circle.second).apply {
            strokeColor = circle.first.strokeColor.toUIColor()
            fillColor = circle.first.fillColor.toUIColor()
            // Android counts in pixels.
            lineWidth = circle.first.strokeWidth / density
        }
    }

    override fun mapView(
        mapView: MKMapView,
        annotationView: MKAnnotationView,
        didChangeDragState: MKAnnotationViewDragState,
        fromOldState: MKAnnotationViewDragState
    ) {
        // A marker with its own icon has to confirm each step, or it stays where it was.
        when (didChangeDragState) {
            MKAnnotationViewDragStateStarting -> annotationView.setDragState(MKAnnotationViewDragStateDragging, animated = true)
            MKAnnotationViewDragStateEnding, MKAnnotationViewDragStateCanceling ->
                annotationView.setDragState(MKAnnotationViewDragStateNone, animated = true)
        }
        val annotation = annotationView.annotation as? Annotation ?: return
        if (didChangeDragState != MKAnnotationViewDragStateEnding) return
        onDragged(annotation.markerID, annotation.coordinate.useContents { LatLng(latitude, longitude) })
    }

    private fun MKAnnotationView.show(marker: MapMarker) {
        setImage(images.getOrPut(marker.icon) { marker.icon.toUIImage() })
        // The tip of the icon shows the position, like on Android.
        setCenterOffset(platform.CoreGraphics.CGPointMake(0.0, -marker.icon.height / density / 2))
        setDraggable(marker.isDraggable)
    }

    private fun ImageBitmap.toUIImage(): UIImage {
        val png = checkNotNull(Image.makeFromBitmap(asSkiaBitmap()).encodeToData()).bytes
        return UIImage.imageWithData(png.toNSData(), scale = density)!!
    }
}

private fun LatLng.toCoordinate() = CLLocationCoordinate2DMake(latitude, longitude)

private fun Color.toUIColor() =
    UIColor(red = red.toDouble(), green = green.toDouble(), blue = blue.toDouble(), alpha = alpha.toDouble())
