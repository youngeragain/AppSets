package xcj.app.starter.android.util

import android.util.Log
import com.elvishew.xlog.Logger
import xcj.app.starter.android.logging.AppLogManager
import xcj.app.starter.foundation.Identifiable
import xcj.app.starter.foundation.purple_composer.IPurpleLogger
import xcj.app.starter.foundation.purple_composer.LoggingState
import xcj.app.starter.test.Purple

class PurpleLoggerForAndroid : IPurpleLogger {

    override var enable: Boolean = false

    override fun tagPrefix(): String? {
        return Purple.TAG
    }

    private fun withTag(tag: String): LoggingState {
        val loggingState = LoggingState(tag, tagPrefix())
        return loggingState
    }

    private fun withMessage(loggingState: LoggingState, message: Any?) {
        loggingState.messages.add(message)
    }

    private fun withThrowable(loggingState: LoggingState, throwable: Throwable?) {
        loggingState.throwable = throwable
    }

    private fun withModule(loggingState: LoggingState, moduleId: Identifiable<String>?) {
        loggingState.moduleId = moduleId
    }

    override fun logWithLevel(level: String, loggingState: LoggingState) {
        if (!enable) {
            return
        }
        // The ComponentFactory can log before Application.onCreate has initialized
        // the file logger. Use Logcat for those very early messages instead of
        // accidentally initializing XLog without a file printer.
        if (!AppLogManager.isInitialized()) {
            val message = loggingState.messages.joinToString(", ")
            val throwable = loggingState.throwable
            when (level) {
                IPurpleLogger.LEVEL_DEBUG -> Log.d(loggingState.tagOverride, message, throwable)
                IPurpleLogger.LEVEL_ERROR -> Log.e(loggingState.tagOverride, message, throwable)
                IPurpleLogger.LEVEL_WARN -> Log.w(loggingState.tagOverride, message, throwable)
                IPurpleLogger.LEVEL_INFO -> Log.i(loggingState.tagOverride, message, throwable)
                IPurpleLogger.LEVEL_VERBOSE -> Log.v(loggingState.tagOverride, message, throwable)
            }
            return
        }
        val logger = AppLogManager.logger(loggingState.tagOverride)
        val message = loggingState.messages.joinToString(", ")
        val throwable = loggingState.throwable
        when (level) {
            IPurpleLogger.LEVEL_DEBUG -> logger.printDebug(message, throwable)
            IPurpleLogger.LEVEL_ERROR -> logger.printError(message, throwable)
            IPurpleLogger.LEVEL_WARN -> logger.printWarn(message, throwable)
            IPurpleLogger.LEVEL_INFO -> logger.printInfo(message, throwable)
            IPurpleLogger.LEVEL_VERBOSE -> logger.printVerbose(message, throwable)
        }
    }

    private fun Logger.printDebug(message: String, throwable: Throwable?) {
        if (throwable == null) d(message) else d(message, throwable)
    }

    private fun Logger.printInfo(message: String, throwable: Throwable?) {
        if (throwable == null) i(message) else i(message, throwable)
    }

    private fun Logger.printWarn(message: String, throwable: Throwable?) {
        if (throwable == null) w(message) else w(message, throwable)
    }

    private fun Logger.printError(message: String, throwable: Throwable?) {
        if (throwable == null) e(message) else e(message, throwable)
    }

    private fun Logger.printVerbose(message: String, throwable: Throwable?) {
        if (throwable == null) v(message) else v(message, throwable)
    }

    fun d(
        tag: String,
        message: Any?,
        tr: Throwable? = null,
        moduleLogConfigProvider: ModuleLogConfigKeyedProvider? = null
    ) {
        if (!enable) {
            return
        }
        if (moduleLogConfigProvider != null && !moduleLogConfigProvider.enable) {
            return
        }
        val loggingState = withTag(tag)
        withModule(loggingState, moduleLogConfigProvider?.key())
        withMessage(loggingState, message)
        withThrowable(loggingState, tr)
        logWithLevel(IPurpleLogger.LEVEL_DEBUG, loggingState)
    }

    fun i(
        tag: String,
        message: Any?,
        tr: Throwable? = null,
        moduleLogConfigProvider: ModuleLogConfigKeyedProvider? = null
    ) {
        if (!enable) {
            return
        }
        if (moduleLogConfigProvider != null && !moduleLogConfigProvider.enable) {
            return
        }
        val loggingState = withTag(tag)
        withModule(loggingState, moduleLogConfigProvider?.key())
        withMessage(loggingState, message)
        withThrowable(loggingState, tr)
        logWithLevel(IPurpleLogger.LEVEL_INFO, loggingState)
    }

    fun e(
        tag: String,
        message: Any?,
        tr: Throwable? = null,
        moduleLogConfigProvider: ModuleLogConfigKeyedProvider? = null
    ) {
        if (!enable) {
            return
        }
        if (moduleLogConfigProvider != null && !moduleLogConfigProvider.enable) {
            return
        }
        val loggingState = withTag(tag)
        withModule(loggingState, moduleLogConfigProvider?.key())
        withMessage(loggingState, message)
        withThrowable(loggingState, tr)
        logWithLevel(IPurpleLogger.LEVEL_ERROR, loggingState)
    }

    fun w(
        tag: String,
        message: Any?,
        tr: Throwable? = null,
        moduleLogConfigProvider: ModuleLogConfigKeyedProvider? = null
    ) {
        if (!enable) {
            return
        }
        if (moduleLogConfigProvider != null && !moduleLogConfigProvider.enable) {
            return
        }
        val loggingState = withTag(tag)
        withModule(loggingState, moduleLogConfigProvider?.key())
        withMessage(loggingState, message)
        withThrowable(loggingState, tr)
        logWithLevel(IPurpleLogger.LEVEL_WARN, loggingState)
    }
}