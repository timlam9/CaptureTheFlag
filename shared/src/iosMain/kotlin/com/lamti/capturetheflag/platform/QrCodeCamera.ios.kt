package com.lamti.capturetheflag.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.CValue
import kotlinx.cinterop.readValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGRect
import platform.CoreGraphics.CGRectZero
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume

/** Asks for the camera the first time, and answers at once later. */
internal suspend fun hasCameraAccess(): Boolean = suspendCancellableCoroutine { continuation ->
    AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { continuation.resume(it) }
}

@Composable
actual fun QrCodeCamera(modifier: Modifier, onCodeScanned: (String) -> Unit) {
    val currentOnCodeScanned by rememberUpdatedState(onCodeScanned)
    val session = remember { AVCaptureSession() }
    val delegate = remember { QrCodeDelegate { currentOnCodeScanned(it) } }
    var isReady by remember { mutableStateOf(false) }

    LaunchedEffect(session) { isReady = hasCameraAccess() && session.scanQrCodes(delegate) }
    if (!isReady) return

    // Starting the camera blocks its thread for a while.
    LaunchedEffect(session) { withContext(Dispatchers.Default) { session.startRunning() } }
    UIKitView(
        modifier = modifier,
        factory = { CameraPreview(session, CGRectZero.readValue()) },
        onRelease = { session.stopRunning() }
    )
}

private fun AVCaptureSession.scanQrCodes(delegate: QrCodeDelegate): Boolean {
    val camera = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: return false
    val input = AVCaptureDeviceInput.deviceInputWithDevice(camera, error = null) ?: return false
    val output = AVCaptureMetadataOutput()
    if (!canAddInput(input) || !canAddOutput(output)) return false
    addInput(input)
    addOutput(output)
    output.setMetadataObjectsDelegate(delegate, dispatch_get_main_queue())
    output.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)
    return true
}

private class QrCodeDelegate(private val onCodeScanned: (String) -> Unit) :
    NSObject(), AVCaptureMetadataOutputObjectsDelegateProtocol {

    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputMetadataObjects: List<*>,
        fromConnection: AVCaptureConnection
    ) {
        didOutputMetadataObjects.filterIsInstance<AVMetadataMachineReadableCodeObject>()
            .firstNotNullOfOrNull { it.stringValue }
            ?.let(onCodeScanned)
    }
}

private class CameraPreview(session: AVCaptureSession, frame: CValue<CGRect>) : UIView(frame) {

    private val preview = AVCaptureVideoPreviewLayer(session = session).apply {
        videoGravity = AVLayerVideoGravityResizeAspectFill
    }

    init {
        layer.addSublayer(preview)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        preview.frame = bounds
    }
}
