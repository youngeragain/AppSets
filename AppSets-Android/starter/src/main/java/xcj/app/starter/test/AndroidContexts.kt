package xcj.app.starter.test

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Environment
import androidx.lifecycle.Lifecycle
import xcj.app.starter.android.util.LocalMessenger
import xcj.app.starter.android.util.PurpleLogger
import java.io.File

class AndroidContexts(application: Application) {
    companion object {
        private const val TAG = "AndroidContexts"
        const val MESSAGE_KEY_ON_APP_GO_BACKGROUND = "on_app_go_background"
    }

    private val activities: LinkedHashMap<Activity, Lifecycle.State> = linkedMapOf()
    private var androidContextFileDir: AndroidContextFileDir? = null

    init {
        LocalApplication.provide(application)
        LocalActivities.provide(activities)
        // These providers and the lifecycle callback must be ready before the
        // first Activity starts. Only directory creation is deferred to IO.
        provideFileDirs(application)
        initComponentLifecycleCallback()
    }

    fun isApplicationInBackground(): Boolean {
        PurpleLogger.current.d(
            TAG, """
            isApplicationInBackground, activities:${activities}
        """.trimIndent()
        )
        for ((_, state) in activities) {
            if (state == Lifecycle.State.RESUMED) {
                return false
            }
        }
        return true
    }

    fun simpleInit() {
        createDirs()
    }

    private fun initComponentLifecycleCallback() {
        val designAppComponentCallback = DesignAppComponentCallback()
        LocalApplication.current.registerActivityLifecycleCallbacks(designAppComponentCallback)
    }

    private fun provideFileDirs(application: Application) {
        runCatching {
            val externalFiles = application.getExternalFilesDir(null) ?: application.filesDir
            val externalCache = application.externalCacheDir ?: application.cacheDir
            val publicDownloads = Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS
            ) ?: File(application.filesDir, "Downloads")

            val fileDir = AndroidContextFileDir(
                dynamicAARDir = File(externalFiles, "dynamic_aar").path,
                dynamicAAROPTDir = File(externalFiles, "dynamic_aar/opt").path,
                errorsCacheDir = File(externalCache, "errors").path,
                logsCacheDir = File(externalCache, "logs").path,
                tempCacheDir = File(externalCache, "temp").path,
                tempFilesCacheDir = File(externalCache, "temp/files").path,
                tempImagesCacheDir = File(externalCache, "temp/images").path,
                tempVideosCacheDir = File(externalCache, "temp/videos").path,
                tempDbsCacheDir = File(externalCache, "temp/dbs").path,
                tempAudiosCacheDir = File(externalCache, "temp/audios").path,
                appSetsShareDir = File(publicDownloads, "AppSets/ContentShare").path,
            )
            androidContextFileDir = fileDir
            LocalAndroidContextFileDir.provide(fileDir)
        }.onFailure {
            PurpleLogger.current.e(
                TAG,
                "provideFileDirs failed, file directories may be unavailable",
                it
            )
        }
    }

    private fun createDirs() {
        val fileDir = androidContextFileDir ?: return
        runCatching {
            listOf(
                fileDir.dynamicAARDir,
                fileDir.dynamicAAROPTDir,
                fileDir.errorsCacheDir,
                fileDir.logsCacheDir,
                fileDir.tempCacheDir,
                fileDir.tempFilesCacheDir,
                fileDir.tempImagesCacheDir,
                fileDir.tempVideosCacheDir,
                fileDir.tempDbsCacheDir,
                fileDir.tempAudiosCacheDir,
                fileDir.appSetsShareDir,
            ).forEach { path ->
                if (!path.isNullOrEmpty()) {
                    File(path).mkdirs()
                }
            }
        }.onFailure {
            PurpleLogger.current.e(TAG, "createDirs failed", it)
        }
    }

    private inner class DesignAppComponentCallback : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            activities[activity] = Lifecycle.State.CREATED
        }

        override fun onActivityStarted(activity: Activity) {
            activities[activity] = Lifecycle.State.STARTED
        }

        override fun onActivityResumed(activity: Activity) {
            activities[activity] = Lifecycle.State.RESUMED
        }

        override fun onActivityPaused(activity: Activity) {
            activities[activity] = Lifecycle.State.CREATED
        }

        override fun onActivityStopped(activity: Activity) {
            activities[activity] = Lifecycle.State.CREATED
        }

        override fun onActivityDestroyed(activity: Activity) {
            activities.remove(activity)
        }

        override fun onActivityPostResumed(activity: Activity) {
            LocalMessenger.post(
                MESSAGE_KEY_ON_APP_GO_BACKGROUND,
                isApplicationInBackground()
            )
        }

        override fun onActivityPostStopped(activity: Activity) {
            LocalMessenger.post(
                MESSAGE_KEY_ON_APP_GO_BACKGROUND,
                isApplicationInBackground()
            )
        }

        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {

        }
    }
}
