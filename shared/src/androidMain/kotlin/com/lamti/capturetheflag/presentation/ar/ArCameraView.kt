package com.lamti.capturetheflag.presentation.ar

import android.annotation.SuppressLint
import android.app.Activity
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import com.google.ar.core.Anchor
import com.google.ar.core.Camera
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.Plane
import com.google.ar.core.Point
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.UnavailableApkTooOldException
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException
import com.google.ar.core.exceptions.UnavailableSdkTooOldException
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.platform.ArCameraListener
import com.lamti.capturetheflag.presentation.arcore.helpers.CloudAnchorManager
import com.lamti.capturetheflag.presentation.arcore.helpers.DisplayRotationHelper
import com.lamti.capturetheflag.presentation.arcore.helpers.TapHelper
import com.lamti.capturetheflag.presentation.arcore.helpers.TrackingStateHelper
import com.lamti.capturetheflag.presentation.arcore.rendering.BackgroundRenderer
import com.lamti.capturetheflag.presentation.arcore.rendering.ObjectRenderer
import com.lamti.capturetheflag.presentation.arcore.rendering.PlaneRenderer
import com.lamti.capturetheflag.presentation.arcore.rendering.PointCloudRenderer
import com.lamti.capturetheflag.presentation.ui.fragments.ar.ArMode
import com.lamti.capturetheflag.utils.CLOUD_ANCHOR_LOGGER_TAG
import com.lamti.capturetheflag.utils.LOGGER_TAG
import io.github.aakira.napier.Napier
import java.io.IOException
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

private val GREEN_COLOR = floatArrayOf(139.0f, 195.0f, 74.0f, 255.0f)
private val RED_COLOR = floatArrayOf(255.0f, 0.0f, 0.0f, 255.0f)

/** Draws what ARCore's camera sees, with the flag on it. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class ArCameraView(
    activity: Activity,
    private val mode: ArMode,
    flagTeam: Team,
    private val flagToFind: String,
    private val listener: ArCameraListener
) : GLSurfaceView(activity), GLSurfaceView.Renderer {

    private val displayRotationHelper = DisplayRotationHelper(activity)
    private val trackingStateHelper = TrackingStateHelper(activity)
    private val tapHelper = TapHelper(activity)
    private val cloudAnchorManager = CloudAnchorManager()

    private val backgroundRenderer = BackgroundRenderer()
    private val virtualObject = ObjectRenderer()
    private val planeRenderer = PlaneRenderer()
    private val pointCloudRenderer = PointCloudRenderer()

    private val flagColor = if (flagTeam == Team.Red) RED_COLOR else GREEN_COLOR
    private val anchorMatrix = FloatArray(16)

    @Volatile private var session: Session? = null
    @Volatile private var flagAnchor: Anchor? = null
    private var isResuming = false
    private var isSearchStarted = false

    init {
        setOnTouchListener(tapHelper)
        preserveEGLContextOnPause = true
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0) // Alpha used for plane blending.
        setRenderer(this)
        renderMode = RENDERMODE_CONTINUOUSLY
        setWillNotDraw(false)
    }

    fun resume() {
        val session = session ?: createSession() ?: return
        try {
            session.resume()
        } catch (e: CameraNotAvailableException) {
            listener.onMessage("Camera not available. Try restarting the app.")
            session.close()
            this.session = null
            return
        }
        isResuming = true
        displayRotationHelper.onResume()
        onResume()
    }

    fun pause() {
        if (!isResuming) return
        isResuming = false
        // The surface goes first, so that it doesn't ask a paused session for a frame.
        onPause()
        displayRotationHelper.onPause()
        session?.pause()
    }

    fun close() {
        pause()
        cloudAnchorManager.clearListeners()
        session?.close()
        session = null
    }

    fun clearFlag() {
        cloudAnchorManager.clearListeners()
        flagAnchor?.detach()
        flagAnchor = null
    }

    private fun createSession(): Session? = try {
        Session(context).apply {
            configure(Config(this).apply { cloudAnchorMode = Config.CloudAnchorMode.ENABLED })
        }.also { session = it }
    } catch (e: Exception) {
        Napier.e("[$LOGGER_TAG] Exception creating session: $e")
        listener.onMessage(
            when (e) {
                is UnavailableApkTooOldException -> "Please update ARCore"
                is UnavailableSdkTooOldException -> "Please update this app"
                is UnavailableDeviceNotCompatibleException -> "This device does not support AR"
                else -> "Failed to create AR session"
            }
        )
        null
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.1f, 0.1f, 0.1f, 1.0f)
        try {
            // Create the texture and pass it to ARCore session to be filled during update().
            backgroundRenderer.createOnGlThread(context)
            planeRenderer.createOnGlThread(context, "models/tri_grid.png")
            pointCloudRenderer.createOnGlThread(context)
            virtualObject.createOnGlThread(context, "models/flag.obj", "models/flag.png")
            virtualObject.setMaterialProperties(0.0f, 2.0f, 0.5f, 6.0f)
        } catch (e: IOException) {
            Napier.e("[$LOGGER_TAG] Failed to read an asset file: $e")
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        displayRotationHelper.onSurfaceChanged(width, height)
        GLES20.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        // Clear screen to notify driver it should not load any pixels from previous frame.
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val session = session ?: return
        try {
            // The perspective matrix and the video background follow the size of the view.
            displayRotationHelper.updateSessionIfNeeded(session)
            session.setCameraTextureName(backgroundRenderer.textureId)
            draw(session, session.update())
        } catch (t: Throwable) {
            // Avoid crashing the application due to unhandled exceptions.
            Napier.e("[$LOGGER_TAG] Exception on the OpenGL thread: $t")
        }
    }

    private fun draw(session: Session, frame: Frame) {
        cloudAnchorManager.onUpdate()
        val camera = frame.camera
        if (mode == ArMode.Placer) handleTap(session, frame, camera)
        backgroundRenderer.draw(frame)

        // Keep the screen unlocked while tracking, but allow it to lock when tracking stops.
        trackingStateHelper.updateKeepScreenOnFlag(camera.trackingState)
        if (camera.trackingState == TrackingState.PAUSED) {
            listener.onMessage(TrackingStateHelper.getTrackingFailureReasonString(camera))
            return
        }
        if (mode == ArMode.Scanner && !isSearchStarted) {
            isSearchStarted = true
            findFlag(session)
        }

        val projection = FloatArray(16).also { camera.getProjectionMatrix(it, 0, 0.1f, 100.0f) }
        val view = FloatArray(16).also { camera.getViewMatrix(it, 0) }
        // The first three components are color scaling factors, the last one the average intensity.
        val colorCorrection = FloatArray(4).also { frame.lightEstimate.getColorCorrection(it, 0) }

        frame.acquirePointCloud().use {
            pointCloudRenderer.update(it)
            pointCloudRenderer.draw(view, projection)
        }
        val planes = session.getAllTrackables(Plane::class.java)
        if (planes.none { it.trackingState == TrackingState.TRACKING }) listener.onMessage(startingMessage)
        planeRenderer.drawPlanes(planes, camera.displayOrientedPose, projection)

        flagAnchor?.takeIf { it.trackingState == TrackingState.TRACKING }?.let {
            it.pose.toMatrix(anchorMatrix, 0)
            virtualObject.updateModelMatrix(anchorMatrix, 1f)
            virtualObject.draw(view, projection, colorCorrection, flagColor)
        }
    }

    private val startingMessage = when (mode) {
        ArMode.Scanner -> "Move your camera around to find your opponent's flag (or wait until the counter hit zero)"
        ArMode.Placer -> "Tap to a discovered area to place your flag"
    }

    // Handle only one tap per frame, as taps are usually low frequency compared to frame rate.
    private fun handleTap(session: Session, frame: Frame, camera: Camera) {
        val tap = tapHelper.poll() ?: return
        if (flagAnchor != null || camera.trackingState != TrackingState.TRACKING) return

        // Hits are sorted by depth. Consider only the closest one on a plane or an oriented point.
        val hit = frame.hitTest(tap).firstOrNull {
            val trackable = it.trackable
            trackable is Plane && trackable.isPoseInPolygon(it.hitPose) &&
                PlaneRenderer.calculateDistanceToPlane(it.hitPose, camera.pose) > 0 ||
                trackable is Point && trackable.orientationMode == Point.OrientationMode.ESTIMATED_SURFACE_NORMAL
        } ?: return
        val anchor = hit.createAnchor()
        flagAnchor = anchor
        listener.onFlagTapped()
        try {
            cloudAnchorManager.hostCloudAnchor(session, anchor) { hosted ->
                Napier.d("[$CLOUD_ANCHOR_LOGGER_TAG] Hosted: ${hosted.cloudAnchorState}")
                if (hosted.cloudAnchorState == Anchor.CloudAnchorState.SUCCESS) {
                    flagAnchor = hosted
                    listener.onFlagHosted(hosted.cloudAnchorId)
                } else {
                    listener.onFlagNotHosted()
                }
            }
        } catch (e: Exception) {
            Napier.e("[$CLOUD_ANCHOR_LOGGER_TAG] The flag can't be hosted: $e")
            listener.onFlagNotHosted()
        }
    }

    private fun findFlag(session: Session) {
        if (flagToFind.isEmpty()) return listener.onFlagNotFound()
        try {
            cloudAnchorManager.resolveCloudAnchor(session, flagToFind) { found ->
                Napier.d("[$CLOUD_ANCHOR_LOGGER_TAG] Resolved: ${found.cloudAnchorState}")
                if (found.cloudAnchorState == Anchor.CloudAnchorState.SUCCESS) {
                    flagAnchor = found
                    listener.onFlagFound()
                } else {
                    listener.onFlagNotFound()
                }
            }
        } catch (e: Exception) {
            Napier.e("[$CLOUD_ANCHOR_LOGGER_TAG] The flag can't be resolved: $e")
            listener.onFlagNotFound()
        }
    }
}
