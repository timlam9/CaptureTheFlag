package com.lamti.capturetheflag.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.presentation.ui.fragments.ar.ArMode
import kotlinx.cinterop.ObjCAction
import kotlinx.coroutines.delay
import platform.ARKit.ARAnchor
import platform.ARKit.ARCoachingGoal
import platform.ARKit.ARCoachingOverlayView
import platform.ARKit.ARPlaneDetectionHorizontal
import platform.ARKit.ARRaycastResult
import platform.ARKit.ARRaycastTarget
import platform.ARKit.ARRaycastTargetAlignment
import platform.ARKit.ARSCNView
import platform.ARKit.ARSCNViewDelegateProtocol
import platform.ARKit.ARTrackingState
import platform.ARKit.ARWorldAlignment
import platform.ARKit.ARWorldTrackingConfiguration
import platform.Foundation.NSBundle
import platform.Foundation.NSSelectorFromString
import platform.SceneKit.SCNGeometry
import platform.SceneKit.SCNMaterial
import platform.SceneKit.SCNNode
import platform.SceneKit.SCNScene
import platform.SceneKit.SCNSceneRendererProtocol
import platform.SceneKit.SCNVector3Make
import platform.UIKit.UIApplication
import platform.UIKit.UIColor
import platform.UIKit.UIImage
import platform.UIKit.UITapGestureRecognizer
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.darwin.NSObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot

private const val METERS_PER_DEGREE = 111_320.0
private const val MIN_DISTANCE = 3.0
private const val MAX_DISTANCE = 12.0
private const val EYE_HEIGHT = -1.4f
private const val CHECK_INTERVAL = 250L
private const val TIMES_TO_FIND = 4

/**
 * ARKit has no cloud anchors. The player's own flag stays where they tapped for as long as they look at it, and the
 * opponents' one is shown towards its position on the map.
 */
@Composable
actual fun ArCamera(
    modifier: Modifier,
    mode: ArMode,
    flagTeam: Team,
    flagToFind: String,
    flagPosition: LatLng,
    playerPosition: LatLng,
    clearedFlags: Int,
    listener: ArCameraListener
) {
    val camera = remember { FlagCamera(mode, flagTeam, listener) }
    var hasAccess by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        hasAccess = hasCameraAccess()
        if (!hasAccess) listener.onMessage("Camera permission is needed to see the flags")
    }
    if (!hasAccess) return

    LaunchedEffect(clearedFlags) { if (clearedFlags > 0) camera.clearFlag() }
    LaunchedEffect(Unit) {
        camera.start()
        if (mode == ArMode.Scanner) camera.findFlag(from = playerPosition, to = flagPosition)
    }
    UIKitView(
        modifier = modifier,
        factory = { camera.view },
        onRelease = { camera.stop() },
        properties = UIKitInteropProperties(interactionMode = UIKitInteropInteractionMode.NonCooperative)
    )
}

private class FlagCamera(
    private val mode: ArMode,
    private val flagTeam: Team,
    private val listener: ArCameraListener
) : NSObject(), ARSCNViewDelegateProtocol {

    val view = ARSCNView().also {
        it.delegate = this
        it.autoenablesDefaultLighting = true
    }

    private var flagAnchor: ARAnchor? = null

    fun start() {
        val configuration = ARWorldTrackingConfiguration()
        if (mode == ArMode.Placer) {
            configuration.planeDetection = ARPlaneDetectionHorizontal
            view.addGestureRecognizer(UITapGestureRecognizer(this, NSSelectorFromString("onTap:")))
            showCoaching()
        } else {
            // x is the east and -z the north.
            configuration.worldAlignment = ARWorldAlignment.ARWorldAlignmentGravityAndHeading
        }
        view.session.runWithConfiguration(configuration)
        UIApplication.sharedApplication.idleTimerDisabled = true
        listener.onMessage(
            when (mode) {
                ArMode.Scanner -> "Move your camera around to find your opponent's flag (or wait until the counter hit zero)"
                ArMode.Placer -> "Tap to a discovered area to place your flag"
            }
        )
    }

    fun stop() {
        view.session.pause()
        UIApplication.sharedApplication.idleTimerDisabled = false
    }

    fun clearFlag() {
        flagAnchor?.let { view.session.removeAnchor(it) }
        flagAnchor = null
    }

    @ObjCAction
    fun onTap(recognizer: UITapGestureRecognizer) {
        if (flagAnchor != null) return
        val query = view.raycastQueryFromPoint(
            recognizer.locationInView(view),
            allowingTarget = ARRaycastTarget.ARRaycastTargetExistingPlaneGeometry,
            alignment = ARRaycastTargetAlignment.ARRaycastTargetAlignmentHorizontal
        ) ?: return
        val hit = view.session.raycast(query).firstOrNull() as? ARRaycastResult ?: return
        flagAnchor = ARAnchor(transform = hit.worldTransform).also { view.session.addAnchor(it) }
        listener.onFlagTapped()
        listener.onFlagHosted(cloudAnchorID = "")
    }

    override fun renderer(renderer: SCNSceneRendererProtocol, nodeForAnchor: ARAnchor): SCNNode? =
        if (nodeForAnchor == flagAnchor) createFlag() else null

    /** The GPS is off by some meters, so the direction counts more than the distance. */
    suspend fun findFlag(from: LatLng, to: LatLng) {
        val north = (to.latitude - from.latitude) * METERS_PER_DEGREE
        val east = (to.longitude - from.longitude) * METERS_PER_DEGREE * cos(from.latitude * PI / 180)
        val distance = hypot(north, east)
        val scale = if (distance < 0.1) 0.0 else distance.coerceIn(MIN_DISTANCE, MAX_DISTANCE) / distance
        val flag = createFlag() ?: return listener.onFlagNotFound()
        flag.position = SCNVector3Make(
            (east * scale).toFloat(),
            EYE_HEIGHT,
            if (scale == 0.0) -MIN_DISTANCE.toFloat() else (-north * scale).toFloat()
        )

        while (view.session.currentFrame?.camera?.trackingState != ARTrackingState.ARTrackingStateNormal) delay(CHECK_INTERVAL)
        view.scene?.rootNode?.addChildNode(flag)
        var timesSeen = 0
        while (timesSeen < TIMES_TO_FIND) {
            delay(CHECK_INTERVAL)
            val isSeen = view.pointOfView?.let { view.isNodeInsideFrustum(flag, withPointOfView = it) } ?: false
            timesSeen = if (isSeen) timesSeen + 1 else 0
        }
        listener.onFlagFound()
    }

    private fun createFlag(): SCNNode? {
        val url = NSBundle.mainBundle.URLForResource("flag", withExtension = "obj") ?: return null
        val model = SCNScene.sceneWithURL(url, options = null, error = null)?.rootNode ?: return null
        val material = SCNMaterial().apply {
            diffuse.contents = UIImage.imageNamed("flag.png")
            multiply.contents = if (flagTeam == Team.Red) UIColor.redColor else UIColor.greenColor
            doubleSided = true
        }
        return SCNNode().apply {
            model.childNodes.filterIsInstance<SCNNode>().forEach { part ->
                (part.geometry as? SCNGeometry)?.materials = listOf(material)
                addChildNode(part)
            }
        }
    }

    private fun showCoaching() {
        val coaching = ARCoachingOverlayView()
        coaching.setSession(view.session)
        coaching.setGoal(ARCoachingGoal.ARCoachingGoalHorizontalPlane)
        coaching.setFrame(view.bounds)
        coaching.autoresizingMask = UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight
        view.addSubview(coaching)
    }
}
