package xcj.app.appsets.ui.compose.camera

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

internal object QrDecoder {
    private val hints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)
    )
    private val reader = ThreadLocal.withInitial {
        MultiFormatReader().apply { setHints(hints) }
    }

    fun decode(
        luminance: ByteArray,
        width: Int,
        height: Int,
    ): String? {
        if (width <= 0 || height <= 0 || luminance.size < width * height) {
            return null
        }
        val source = PlanarYUVLuminanceSource(
            luminance,
            width,
            height,
            0,
            0,
            width,
            height,
            false
        )
        return runCatching {
            reader.get()!!.decode(BinaryBitmap(HybridBinarizer(source))).text
        }.getOrNull()
    }
}
