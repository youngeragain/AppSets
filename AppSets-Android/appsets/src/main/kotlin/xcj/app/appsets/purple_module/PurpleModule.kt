package xcj.app.appsets.purple_module

import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import xcj.app.appsets.settings.AppSetsModuleSettings
import xcj.app.starter.android.IPurpleModule
import xcj.app.starter.android.ModuleHelper
import xcj.app.starter.android.ModuleRouter
import xcj.app.starter.android.PurpleModulePageUri
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.test.AndroidEvent
import xcj.app.starter.test.LocalPurpleCoroutineScope

class PurpleModule : ModuleRouter, IPurpleModule {
    companion object {
        private const val TAG = "PurpleModuleMain"
    }

    suspend fun onAndroidEvent(event: AndroidEvent) {
        if ("onApplicationCreated" == event.name) {
            PurpleLogger.current.d(TAG, "initModule")
            ModuleHelper.moduleInitHooks(this)
        }
    }

    override suspend fun initModule() {
        val settings = AppSetsModuleSettings.get()
        settings.init()
        // Notification channels are not needed for the first frame. Build them
        // after the essential settings so they do not extend the Ready gate.
        LocalPurpleCoroutineScope.current.launch(Dispatchers.IO) {
            runCatching {
                settings.initDeferredComponents()
            }.onFailure { throwable ->
                PurpleLogger.current.e(
                    TAG,
                    "deferred module initialization failed",
                    throwable
                )
            }
        }
    }

    override fun findSupportPageUri(uri: PurpleModulePageUri): Intent? {
        return null
    }
}