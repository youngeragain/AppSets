package xcj.app.starter.android.ui.base.platform

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import xcj.app.starter.android.ActivityThemeInterface
import xcj.app.starter.android.SystemContentSelectionCallback
import xcj.app.starter.android.ui.base.DesignInterface
import xcj.app.starter.android.util.ThemeUtil

abstract class DesignComponentActivity :
    ComponentActivity(), ActivityThemeInterface, DesignInterface {
    companion object {
        private const val TAG = "DesignComponentActivity"
        const val CREATE_BY_DEFAULT = "DEFAULT"
        const val CREATE_BY_REFLECTION = "REFLECTION"
    }

    private var systemContentSelectionCallback: SystemContentSelectionCallback? = null
    private val forResultLaunchers = mutableMapOf<Int, ActivityResultLauncher<Intent>>()

    /**
     * Launches an intent for result without the deprecated
     * Activity.startActivityForResult path.
     */
    fun launchForResult(intent: Intent, requestCode: Int) {
        val launcher = forResultLaunchers.getOrPut(requestCode) {
            activityResultRegistry.register(
                "design_for_result_$requestCode",
                ActivityResultContracts.StartActivityForResult()
            ) { result ->
                onDesignActivityResult(requestCode, result.resultCode, result.data)
            }
        }
        launcher.launch(intent)
    }

    /** Result callback used by [launchForResult]. */
    protected open fun onDesignActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
    }

    override fun setSystemContentSelectionCallback(callback: SystemContentSelectionCallback?) {
        this.systemContentSelectionCallback = callback
    }

    override fun getSystemContentSelectionCallback(): SystemContentSelectionCallback? {
        val returnSystemContentSelectionCallback = systemContentSelectionCallback
        if (returnSystemContentSelectionCallback !== null && returnSystemContentSelectionCallback.removeSelfOnDone()) {
            this.systemContentSelectionCallback = null
        }
        return returnSystemContentSelectionCallback
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        return super.dispatchTouchEvent(ev)
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean {
        return super.onTouchEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeUtil.onCreate(
            this,
            this
        )

        if (isKeepScreenOn()) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        if (isLayoutInCutOut()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val params = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                window.attributes = params
            }
        }
    }

    override fun onResume() {
        ThemeUtil.onResume(
            this,
            this
        )
        super.onResume()
    }


    override fun onDestroy() {
        super.onDestroy()
    }

    override fun setupSystemBars(isLight: Boolean) {
        ThemeUtil.setUpSystemBars(
            this,
            this
        )
    }

    override fun <I, C : ActivityResultContract<I, *>> getActivityResultLauncher(
        contractClass: Class<C>,
        requestPrams: Any?
    ): ActivityResultLauncher<I>? {
        return null
    }
}