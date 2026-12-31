package com.lamti.capturetheflag.platform

import android.graphics.ImageFormat
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.lamti.capturetheflag.utils.LOGGER_TAG
import io.github.aakira.napier.Napier
import java.nio.ByteBuffer

class QrCodeAnalyzer(
    private val onQrCodeScanned: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private val supportedImageFormats = listOf(
        ImageFormat.YUV_420_888,
        ImageFormat.YUV_422_888,
        ImageFormat.YUV_444_888,
    )

    private val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
    }

    override fun analyze(image: ImageProxy) = image.use {
        if (it.format !in supportedImageFormats) return
        val plane = it.planes.first()
        val source = PlanarYUVLuminanceSource(
            plane.buffer.toByteArray(), plane.rowStride, it.height, 0, 0, it.width, it.height, false
        )
        val code = try {
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        } catch (_: ReaderException) {
            return // Most frames have no code.
        } finally {
            reader.reset()
        }
        Napier.d("[$LOGGER_TAG] Scanned a code")
        onQrCodeScanned(code)
    }

    private fun ByteBuffer.toByteArray(): ByteArray {
        rewind()
        return ByteArray(remaining()).also {
            get(it)
        }
    }
}
