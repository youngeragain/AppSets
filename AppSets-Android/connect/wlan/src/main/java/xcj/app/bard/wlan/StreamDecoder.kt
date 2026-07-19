package xcj.app.bard.wlan

import android.media.MediaCodec
import android.media.MediaFormat
import android.util.Log
import android.view.Surface
import java.nio.ByteBuffer

class StreamDecoder(private val surface: Surface) {
    companion object {
        private const val TAG = "StreamDecoder"
        private const val VIDEO_MIME_TYPE = MediaFormat.MIMETYPE_VIDEO_AVC
    }

    private var decoder: MediaCodec? = null
    private var isConfigured = false

    fun init(width: Int, height: Int) {
        try {
            val format = MediaFormat.createVideoFormat(VIDEO_MIME_TYPE, width, height)
            decoder = MediaCodec.createDecoderByType(VIDEO_MIME_TYPE)
            decoder?.configure(format, surface, null, 0)
            decoder?.start()
            isConfigured = true
            Log.d(TAG, "Decoder initialized for $width x $height")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to init decoder", e)
        }
    }

    fun decodeChunk(data: ByteArray, isKeyFrame: Boolean) {
        if (!isConfigured) {
            // We might need to extract width/height from SPS/PPS in a real scenario
            // For now, assume a standard size or wait for first frame
            init(1080, 1920) // Fallback or dynamic detection needed
        }

        val decoder = decoder ?: return
        try {
            val inputBufferIndex = decoder.dequeueInputBuffer(10000)
            if (inputBufferIndex >= 0) {
                val inputBuffer = decoder.getInputBuffer(inputBufferIndex) ?: return
                inputBuffer.clear()
                inputBuffer.put(data)
                decoder.queueInputBuffer(
                    inputBufferIndex,
                    0,
                    data.size,
                    System.nanoTime() / 1000,
                    0
                )
            }

            val bufferInfo = MediaCodec.BufferInfo()
            var outputBufferIndex = decoder.dequeueOutputBuffer(bufferInfo, 10000)
            while (outputBufferIndex >= 0) {
                decoder.releaseOutputBuffer(outputBufferIndex, true) // render = true
                outputBufferIndex = decoder.dequeueOutputBuffer(bufferInfo, 0)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Decoding error", e)
        }
    }

    fun release() {
        isConfigured = false
        try {
            decoder?.stop()
            decoder?.release()
            decoder = null
        } catch (e: Exception) {
            Log.e(TAG, "Release error", e)
        }
    }
}
