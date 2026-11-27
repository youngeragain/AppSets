package xcj.app.starter.android

import android.app.Application
import android.content.res.Configuration
import android.os.Build
import xcj.app.starter.android.logging.AppLogManager
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.test.LocalPurple
import xcj.app.starter.test.Purple

open class DesignApplication : Application() {
    companion object {
        private const val TAG = "DesignApplication"
    }

    @Volatile
    private var frameworkInitialized = false

    override fun onCreate() {
        super.onCreate()
        // The crash screen runs in its own process and must not bootstrap the
        // whole application (which may itself fail again).
        if (isCrashProcess()) {
            return
        }
        // Initialize logging before Purple starts emitting logs.
        AppLogManager.init(this)
        AppLogManager.installCrashHandler()
        // Runtime apps are never Android Studio previews. Set this synchronously
        // before any Activity/Repository can be created, otherwise ApiProvider may
        // cache a preview-only proxy and all network requests return empty data.
        ProjectConstants.IS_IN_ANDROID_STUDIO_PREVIEW = false
        purpleBootstrap(false)
        frameworkInitialized = true
    }

    open fun purpleBootstrap(isTest: Boolean) {
        PurpleLogger.current.enable = isTest
        Purple().bootstrap(this)
    }

    private fun isCrashProcess(): Boolean {
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            runCatching {
                Class.forName("android.app.ActivityThread")
                    .getMethod("currentProcessName")
                    .invoke(null) as? String
            }.getOrNull()
        }
        return processName?.endsWith(":crash") == true
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!frameworkInitialized) {
            return
        }
        LocalPurple.current.onTrimMemory(level)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        if (!frameworkInitialized) {
            return
        }
        LocalPurple.current.onLowMemory()

    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!frameworkInitialized) {
            return
        }
        LocalPurple.current.onConfigurationChanged(newConfig)
    }
}