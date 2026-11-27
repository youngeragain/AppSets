package xcj.app.starter.test

import android.os.Process
import kotlinx.coroutines.CoroutineExceptionHandler
import xcj.app.starter.android.logging.AppLogManager
import xcj.app.starter.android.util.PurpleLogger

class DesignExceptionHandler : Thread.UncaughtExceptionHandler {
    companion object {
        private const val TAG = "DesignExceptionHandler"
    }

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        PurpleLogger.current.e(TAG, "$thread throw exception:${throwable.message}", throwable)
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        if (defaultHandler != null && defaultHandler !== this) {
            // AppLogManager's crash handler records the report synchronously and
            // then delegates to the platform handler.
            defaultHandler.uncaughtException(thread, throwable)
            return
        }
        AppLogManager.recordCrash(thread, throwable)
        Process.killProcess(Process.myPid())
    }

    val coExceptionHandler: CoroutineExceptionHandler = CoroutineExceptionHandler { _, e ->
        PurpleLogger.current.e(TAG, "Coroutine throw exception:${e.message}", e)
        AppLogManager.recordCrash(null, e)
    }
}
