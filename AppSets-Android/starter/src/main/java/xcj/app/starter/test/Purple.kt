package xcj.app.starter.test

import android.app.Application
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import xcj.app.starter.android.util.PurpleLogger

class Purple {

    companion object {
        const val TAG = "Purple"
    }

    /**
     * 避免在android application初始化处调用而导致启动时间过长
     */
    fun bootstrap(any: Any) {
        PurpleLogger.current.d(TAG, "bootstrap, any:$any")
        val timeMeasure = TimeMeasure()
        val simplePurpleContext = if (any is Application) {
            SimplePurpleForAndroidContext(any)
        } else {
            PurpleLogger.current.d(
                TAG,
                "bootstrap, to do, make others platform is possible!"
            )
            null
        }
        if (simplePurpleContext == null) {
            PurpleLogger.current.d(
                TAG,
                "bootstrap, simplePurpleContext is null, return."
            )
            return
        }

        LocalPurple.provide(simplePurpleContext)
        // Publish synchronously so UI composition cannot observe a missing
        // publisher while the heavier definition loading runs on IO.
        LocalPurpleEventPublisher.provide(simplePurpleContext)

        LocalPurpleCoroutineScope.current.launch(Dispatchers.IO) {
            try {
                simplePurpleContext.onInit()
                simplePurpleContext.onStart()
                simplePurpleContext.onRefresh()
                simplePurpleContext.onReady()
                PurpleLogger.current.d(
                    TAG,
                    "prepare for ready time spend:${timeMeasure.snapshot().latestDiff()}ms"
                )
            } catch (throwable: Throwable) {
                PurpleLogger.current.e(
                    TAG,
                    "Purple bootstrap failed, using partial initialization",
                    throwable
                )
            } finally {
                // Never leave UI/VM initialization waiting forever on a failed
                // module init. Callers that need strict readiness can inspect
                // isReady and log the partial state.
                simplePurpleContext.markReady()
            }
        }
    }
}