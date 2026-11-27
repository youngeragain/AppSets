package xcj.app.container

import xcj.app.starter.android.DesignApplication

class App : DesignApplication() {

    override fun onCreate() {
        super.onCreate()
    }

    override fun purpleBootstrap(isTest: Boolean) {
        // Logging is disabled by default and can be enabled from Settings > Log.
        // Do not force the framework logger on just because this is a debug build.
        super.purpleBootstrap(false)
    }
}

