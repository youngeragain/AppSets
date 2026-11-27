package xcj.app.bard.wlan

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.nio.ByteBuffer

class CameraStreamManager(
    private val context: Context,
    private val onVideoStreamChunk: (ByteArray, Boolean) -> Unit
) {
    companion object {
        private const val TAG = "CameraStreamManager"
        private const val VIDEO_MIME_TYPE = MediaFormat.MIMETYPE_VIDEO_AVC
        private const val VIDEO_FRAME_RATE = 30
        private const val VIDEO_IFRAME_INTER = 1
    }

    private var encoder: MediaCodec? = null
    private var isRunning = false
    private var cameraProvider: ProcessCameraProvider? = null

    fun startStreaming(lifecycleOwner: LifecycleOwner) {
        if (isRunning) return
        isRunning = true

        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            cameraProvider = cameraProviderFuture.get()

            // Fixed size for simplicity, can be adjusted
            val width = 1280
            val height = 720

            setupEncoder(width, height)
            val inputSurface = encoder?.createInputSurface() ?: return@addListener
            encoder?.start()

            val resolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        Size(width, height),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                )
                .build()
            val preview = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
                .build()

            preview.setSurfaceProvider { request ->
                request.provideSurface(inputSurface, ContextCompat.getMainExecutor(context)) {
                    // Result handling
                }
            }

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                cameraProvider?.unbindAll()
                cameraProvider?.bindToLifecycle(lifecycleOwner, cameraSelector, preview)

                // Start draining encoder in a background thread or similar
                Thread {
                    drainEncoder()
                }.start()

            } catch (e: Exception) {
                Log.e(TAG, "Use case binding failed", e)
                stopStreaming()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun setupEncoder(width: Int, height: Int) {
        val format = MediaFormat.createVideoFormat(VIDEO_MIME_TYPE, width, height)
        format.setInteger(
            MediaFormat.KEY_COLOR_FORMAT,
            MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
        )
        format.setInteger(MediaFormat.KEY_BIT_RATE, 2000000)
        format.setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FRAME_RATE)
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, VIDEO_IFRAME_INTER)

        encoder = MediaCodec.createEncoderByType(VIDEO_MIME_TYPE)
        encoder?.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
    }

    private fun drainEncoder() {
        val bufferInfo = MediaCodec.BufferInfo()
        while (isRunning) {
            val encoder = encoder ?: break
            try {
                val outputBufferIndex = encoder.dequeueOutputBuffer(bufferInfo, 10000)
                if (outputBufferIndex >= 0) {
                    val outputBuffer = encoder.getOutputBuffer(outputBufferIndex) ?: continue

                    val data = ByteArray(bufferInfo.size)
                    outputBuffer.get(data)

                    val isKeyFrame = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                    onVideoStreamChunk(data, isKeyFrame)

                    encoder.releaseOutputBuffer(outputBufferIndex, false)

                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Encoder draining failed", e)
                break
            }
        }
    }

    fun stopStreaming() {
        isRunning = false
        cameraProvider?.unbindAll()
        cameraProvider = null

        try {
            encoder?.stop()
            encoder?.release()
        } catch (e: Exception) {
        }
        encoder = null
    }
}
