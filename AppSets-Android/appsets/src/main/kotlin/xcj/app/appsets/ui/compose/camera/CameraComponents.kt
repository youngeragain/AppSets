package xcj.app.appsets.ui.compose.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Size
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import xcj.app.appsets.util.ktx.writeBitmap
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.test.LocalAndroidContextFileDir
import java.io.File
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.max

class CameraComponents {
    companion object {
        private const val TAG = "CameraComponents"
        private const val MAX_CAPTURE_SIDE = 1600
    }

    private lateinit var mainExecutor: Executor
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var cameraTakeExecutor: ExecutorService
    private lateinit var cameraController: LifecycleCameraController
    private var preview: PreviewView? = null
    private var boundLifecycleOwner: LifecycleOwner? = null
    private var isBound = false
    private lateinit var captureCacheDir: File

    @Volatile
    private var capturing = false

    fun prepare(context: Context) {
        mainExecutor = ContextCompat.getMainExecutor(context)
        cameraExecutor = Executors.newSingleThreadExecutor()
        cameraTakeExecutor = Executors.newSingleThreadExecutor()
        cameraController = LifecycleCameraController(context)
        // Bound the capture resolution up front. Decoding and scaling a full
        // sensor frame was the slowest part of taking a picture.
        cameraController.setImageCaptureResolutionSelector(
            ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        Size(1600, 1200),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                )
                .build()
        )
        cameraController.imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
        // Resolve the cache directory on the composition thread instead of
        // reading a CompositionLocal from the capture callback.
        val cacheDirPath = LocalAndroidContextFileDir.current.tempImagesCacheDir
            ?: File(context.cacheDir, "content_selection_camera").absolutePath
        captureCacheDir = File(cacheDirPath).apply { mkdirs() }
    }

    fun attachPreview(preview: PreviewView){
        this.preview = preview
    }

    fun detachPreview(){
        this.preview = null
    }

    fun getCameraExecutor(): Executor{
        return cameraExecutor
    }

    fun getCameraController(): CameraController{
        return cameraController
    }

    fun bindToLifecycle(
        lifecycleOwner: LifecycleOwner,
    ) {
        PurpleLogger.current.d(TAG, "bindToLifecycle")
        boundLifecycleOwner = lifecycleOwner
        cameraController.unbind()
        cameraController.bindToLifecycle(lifecycleOwner)
        isBound = true
    }

    fun close() {
        PurpleLogger.current.d(TAG, "close")
        detachPreview()
        removeImageAnalysisAnalyzer()
        stopCamera()
        if (::cameraController.isInitialized) {
            cameraController.unbind()
        }
        boundLifecycleOwner = null
        isBound = false
        cameraExecutor.shutdown()
        cameraTakeExecutor.shutdown()
    }

    fun startCamera() {
        PurpleLogger.current.d(TAG, "startCamera")
        // Keep the controller bound while the page is alive and only re-attach
        // the preview surface. Re-binding on every open/close made the second
        // preview session fail silently.
        val owner = boundLifecycleOwner ?: return
        if (!isBound) {
            bindToLifecycle(owner)
        }
        preview?.controller = cameraController
    }

    fun stopCamera() {
        PurpleLogger.current.d(TAG, "stopCamera")
        if (preview?.controller === cameraController) {
            preview?.controller = null
        }
    }

    fun takePicture(
        onPictureTaken: (File) -> Unit,
        onCaptureError: (Throwable) -> Unit = {},
    ) {
        if (!::cameraController.isInitialized || capturing) {
            return
        }
        capturing = true
        PurpleLogger.current.d(TAG, "takePicture")
        cameraController.takePicture(
            cameraTakeExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    var bitmap: Bitmap? = null
                    try {
                        bitmap = image.toCapturedBitmap()
                        val file = File(captureCacheDir, "${UUID.randomUUID()}.jpg")
                        file.writeBitmap(bitmap, Bitmap.CompressFormat.JPEG, 85)
                        PurpleLogger.current.d(
                            TAG,
                            "takePicture, onCaptureSuccess, finish!, picture:$file"
                        )
                        mainExecutor.execute { onPictureTaken(file) }
                    } catch (throwable: Throwable) {
                        PurpleLogger.current.d(
                            TAG,
                            "takePicture, onCaptureSuccess failed:${throwable.message}"
                        )
                        mainExecutor.execute { onCaptureError(throwable) }
                    } finally {
                        bitmap?.recycle()
                        image.close()
                        capturing = false
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    PurpleLogger.current.d(TAG, "takePicture, onError, e:${exception.message}")
                    capturing = false
                    mainExecutor.execute { onCaptureError(exception) }
                }

                override fun onPostviewBitmapAvailable(bitmap: Bitmap) {
                    PurpleLogger.current.d(TAG, "takePicture, onPostviewBitmapAvailable")
                }
            })
    }

    /**
     * Converts the captured frame, applies the sensor rotation and scales large
     * captures down before encoding. Full-resolution PNG encoding was the main
     * reason captures felt slow and could stall the capture pipeline.
     */
    private fun ImageProxy.toCapturedBitmap(): Bitmap {
        val raw = toBitmap()
        val rotation = imageInfo.rotationDegrees
        val rotated = if (rotation == 0) {
            raw
        } else {
            Bitmap.createBitmap(
                raw,
                0,
                0,
                raw.width,
                raw.height,
                Matrix().apply { postRotate(rotation.toFloat()) },
                true
            ).also {
                if (it !== raw) raw.recycle()
            }
        }
        val largestSide = max(rotated.width, rotated.height)
        if (largestSide <= MAX_CAPTURE_SIDE) {
            return rotated
        }
        val scale = MAX_CAPTURE_SIDE.toFloat() / largestSide
        return Bitmap.createScaledBitmap(
            rotated,
            (rotated.width * scale).toInt().coerceAtLeast(1),
            (rotated.height * scale).toInt().coerceAtLeast(1),
            true
        ).also {
            if (it !== rotated) rotated.recycle()
        }
    }

    fun setImageAnalysisAnalyzer(analyzer: ImageAnalysis.Analyzer) {
        cameraController.setImageAnalysisAnalyzer(cameraExecutor, analyzer)
    }

    fun removeImageAnalysisAnalyzer() {
        cameraController.clearImageAnalysisAnalyzer()
    }
}