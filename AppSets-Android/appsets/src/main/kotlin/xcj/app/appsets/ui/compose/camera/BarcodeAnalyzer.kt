package xcj.app.appsets.ui.compose.camera

import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import xcj.app.starter.android.util.PurpleLogger
import java.util.concurrent.Executor

/**
 * Lightweight QR decoder backed by ZXing.
 *
 * It reads the Y plane of the CameraX YUV frame directly, so no bitmap
 * allocation or JPEG conversion is needed per frame.
 */
class BarcodeAnalyzer(
    private val callbackExecutor: Executor,
    private val onBarcodeDetected: (String) -> Unit,
) : ImageAnalysis.Analyzer {

    companion object {
        private const val TAG = "BarcodeAnalyzer"
        private const val DUPLICATE_WINDOW_MS = 1200L
    }

    @Volatile
    private var lastText: String? = null

    @Volatile
    private var lastDetectedAt: Long = 0L

    override fun analyze(image: ImageProxy) {
        try {
            val text = decode(image) ?: return
            val now = SystemClock.elapsedRealtime()
            if (text == lastText && now - lastDetectedAt < DUPLICATE_WINDOW_MS) {
                return
            }
            lastText = text
            lastDetectedAt = now
            callbackExecutor.execute {
                onBarcodeDetected(text)
            }
        } catch (throwable: Throwable) {
            PurpleLogger.current.d(TAG, "analyze failed:${throwable.message}")
        } finally {
            image.close()
        }
    }

    private fun decode(image: ImageProxy): String? {
        val yPlane = image.planes.firstOrNull() ?: return null
        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0) {
            return null
        }
        val luminance = readLuminance(yPlane, width, height) ?: return null
        return QrDecoder.decode(luminance, width, height)
    }

    private fun readLuminance(
        plane: ImageProxy.PlaneProxy,
        width: Int,
        height: Int,
    ): ByteArray? {
        val buffer = plane.buffer
        buffer.rewind()
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        if (rowStride <= 0 || pixelStride <= 0) {
            return null
        }
        val output = ByteArray(width * height)
        val row = ByteArray(rowStride)
        var outputOffset = 0
        repeat(height) {
            val remaining = buffer.remaining()
            if (remaining <= 0) {
                return null
            }
            val read = minOf(rowStride, remaining)
            buffer.get(row, 0, read)
            var x = 0
            var sourceIndex = 0
            while (x < width && sourceIndex < read) {
                output[outputOffset + x] = row[sourceIndex]
                x++
                sourceIndex += pixelStride
            }
            outputOffset += width
        }
        return output
    }
}
