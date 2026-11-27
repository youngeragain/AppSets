package xcj.app.bard.wlan

import android.content.Context
import android.os.Build
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.util.DisplayMetrics
import android.util.Log
import android.view.Surface
import android.view.WindowManager
import java.nio.ByteBuffer

class ScreenStreamManager(
    private val context: Context,
    private val onVideoStreamChunk: (ByteArray, Boolean) -> Unit
) {
    companion object {
        private const val TAG = "ScreenStreamManager"
        private const val VIDEO_MIME_TYPE = MediaFormat.MIMETYPE_VIDEO_AVC
        private const val VIDEO_FRAME_RATE = 30
        private const val VIDEO_IFRAME_INTER = 1 // 1 second between I-frames
    }

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var encoder: MediaCodec? = null

    private var isRunning = false
    private var handlerThread: HandlerThread? = null
    private var handler: Handler? = null

    fun startStreaming(resultCode: Int, data: Intent) {
        if (isRunning) return
        isRunning = true

        val mpManager =
            context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjection = mpManager.getMediaProjection(resultCode, data)

        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.maximumWindowMetrics.bounds
        } else {
            null
        }
        val metrics = context.resources.displayMetrics
        val width = bounds?.width() ?: metrics.widthPixels
        val height = bounds?.height() ?: metrics.heightPixels
        val dpi = metrics.densityDpi

        setupEncoder(width, height)
        val inputSurface = encoder?.createInputSurface() ?: return

        encoder?.start()

        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "ScreenStream",
            width, height, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC,
            inputSurface,
            null, null
        )

        handlerThread = HandlerThread("ScreenStreamThread")
        handlerThread?.start()
        handler = Handler(handlerThread!!.looper)

        handler?.post {
            drainEncoder()
        }
    }

    private fun setupEncoder(width: Int, height: Int) {
        val format = MediaFormat.createVideoFormat(VIDEO_MIME_TYPE, width, height)
        format.setInteger(
            MediaFormat.KEY_COLOR_FORMAT,
            MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
        )
        format.setInteger(MediaFormat.KEY_BIT_RATE, 2000000) // 2 Mbps
        format.setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FRAME_RATE)
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, VIDEO_IFRAME_INTER)

        encoder = MediaCodec.createEncoderByType(VIDEO_MIME_TYPE)
        encoder?.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
    }

    private fun drainEncoder() {
        val bufferInfo = MediaCodec.BufferInfo()
        while (isRunning) {
            val encoder = encoder ?: break
            val outputBufferIndex = encoder.dequeueOutputBuffer(bufferInfo, 10000)
            if (outputBufferIndex >= 0) {
                val outputBuffer = encoder.getOutputBuffer(outputBufferIndex) ?: continue

                // Read the data
                val data = ByteArray(bufferInfo.size)
                outputBuffer.get(data)

                val isKeyFrame = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                onVideoStreamChunk(data, isKeyFrame)

                encoder.releaseOutputBuffer(outputBufferIndex, false)

                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    break
                }
            } else if (outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                // Config data (SPS/PPS) usually here or in first buffer
                val format = encoder.outputFormat
                Log.d(TAG, "Encoder format changed: $format")
            }
        }
    }

    fun stopStreaming() {
        isRunning = false
        handlerThread?.quitSafely()
        handlerThread = null
        handler = null

        virtualDisplay?.release()
        virtualDisplay = null

        encoder?.stop()
        encoder?.release()
        encoder = null

        mediaProjection?.stop()
        mediaProjection = null
    }
}
