package xcj.app.appsets.util

import android.app.Activity
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import androidx.compose.ui.geometry.Rect
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import xcj.app.appsets.util.ktx.writeBitmap
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.test.LocalAndroidContextFileDir
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.roundToInt

private const val TAG = "ComposeHelper"

internal suspend fun saveComposeNodeAsBitmap(
    activity: Activity,
    bounds: Rect,
    view: View,
): File {
    // View drawing and PixelCopy are UI operations; capture on the main thread.
    val bitmap = withContext(Dispatchers.Main.immediate) {
        val targetBitmap = createBitmap(
            bounds.width.roundToInt(),
            bounds.height.roundToInt()
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // PixelCopy is asynchronous. Wait until the copy callback has run
            // before returning the bitmap to the caller.
            suspendCancellableCoroutine<Unit> { continuation ->
                PixelCopy.request(
                    activity.window,
                    android.graphics.Rect(
                        bounds.left.toInt(),
                        bounds.top.toInt(),
                        bounds.right.toInt(),
                        bounds.bottom.toInt()
                    ),
                    targetBitmap,
                    { result ->
                        if (result != PixelCopy.SUCCESS) {
                            PurpleLogger.current.d(
                                TAG,
                                "saveComposeNodeAsBitmap, PixelCopy failed with result:$result"
                            )
                        }
                        if (continuation.isActive) {
                            continuation.resume(Unit)
                        }
                    },
                    Handler(Looper.getMainLooper())
                )
            }
        } else {
            targetBitmap.applyCanvas(view::draw)
        }
        targetBitmap
    }

    return withContext(Dispatchers.IO) {
        val cacheDir = LocalAndroidContextFileDir.current.tempImagesCacheDir
        val fileName = "${UUID.randomUUID()}.png"
        val file = File(cacheDir, fileName)
        runCatching {
            file.createNewFile()
            file.writeBitmap(bitmap, Bitmap.CompressFormat.PNG, 85)
        }.onFailure {
            PurpleLogger.current.d(
                TAG,
                "saveComposeNodeAsBitmap, save failure with name:$fileName, ${it.message}"
            )
        }.onSuccess {
            PurpleLogger.current.d(
                TAG,
                "saveComposeNodeAsBitmap, save success with name:$fileName"
            )
        }
        file
    }
}
