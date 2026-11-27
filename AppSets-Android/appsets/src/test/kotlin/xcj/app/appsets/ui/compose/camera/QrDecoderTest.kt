package xcj.app.appsets.ui.compose.camera

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Test

class QrDecoderTest {
    @Test
    fun decodesGeneratedQrCode() {
        val content = "asqr:login:provider:code:new"
        val size = 240
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        val luminance = ByteArray(size * size) { index ->
            val x = index % size
            val y = index / size
            if (matrix[x, y]) 0.toByte() else 255.toByte()
        }

        assertEquals(content, QrDecoder.decode(luminance, size, size))
    }
}
