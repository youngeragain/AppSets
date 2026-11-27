package xcj.app.starter.android.crash

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Process
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import xcj.app.starter.R

/**
 * Crash screen, hosted in a separate :crash process so it survives the main
 * process being terminated by the uncaught exception handler.
 */
class CrashActivity : Activity() {

    companion object {
        const val EXTRA_CRASH_REPORT = "extra_crash_report"

        private const val ACTION_BACKGROUND = 0xFFE4E9F7.toInt()
        private const val ACTION_TEXT = 0xFF31518A.toInt()
        private const val RIPPLE_COLOR = 0x22000000
        private const val DETAILS_BACKGROUND = 0xFFF5F5F5.toInt()
    }

    private lateinit var detailsScroll: ScrollView
    private lateinit var detailsSpacer: View
    private lateinit var toggleLogsButton: TextView
    private var logsVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val report = intent.getStringExtra(EXTRA_CRASH_REPORT).orEmpty()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(32), dp(24), dp(24))
            setBackgroundColor(Color.WHITE)
        }

        root.addView(
            TextView(this).apply {
                text = getString(R.string.crash_title)
                textSize = 22f
                setTextColor(Color.BLACK)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        root.addView(
            TextView(this).apply {
                text = getString(R.string.crash_message)
                textSize = 14f
                setTextColor(Color.DKGRAY)
                setPadding(0, dp(12), 0, dp(4))
            }
        )

        toggleLogsButton = TextView(this).apply {
            text = getString(R.string.crash_show_logs)
            textSize = 14f
            setTextColor(ACTION_TEXT)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(8), dp(16), dp(8))
            isClickable = true
            isFocusable = true
            background = RippleDrawable(
                ColorStateList.valueOf(RIPPLE_COLOR),
                GradientDrawable().apply {
                    setColor(0xFFEEF1FA.toInt())
                    cornerRadius = 20f * density
                },
                null
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener { toggleLogsVisibility() }
        }
        root.addView(toggleLogsButton)

        detailsScroll = ScrollView(this).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        detailsScroll.addView(
            TextView(this).apply {
                text = report.ifEmpty { getString(R.string.crash_message) }
                textSize = 11f
                setTextColor(Color.DKGRAY)
                typeface = Typeface.MONOSPACE
                setTextIsSelectable(true)
                setPadding(dp(12), dp(12), dp(12), dp(12))
                setBackgroundColor(DETAILS_BACKGROUND)
            }
        )
        root.addView(detailsScroll)

        detailsSpacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 0, 1f)
        }
        root.addView(detailsSpacer)

        root.addView(
            createActionButton(getString(R.string.crash_restart)) {
                restartApp()
            }
        )

        setContentView(root)
    }

    private fun toggleLogsVisibility() {
        logsVisible = !logsVisible
        detailsScroll.visibility = if (logsVisible) View.VISIBLE else View.GONE
        detailsSpacer.visibility = if (logsVisible) View.GONE else View.VISIBLE
        toggleLogsButton.text = getString(
            if (logsVisible) R.string.crash_hide_logs else R.string.crash_show_logs
        )
    }

    private fun createActionButton(text: String, onClick: () -> Unit): TextView {
        val density = resources.displayMetrics.density
        val cornerRadius = 24f * density
        val background = GradientDrawable().apply {
            setColor(ACTION_BACKGROUND)
            this.cornerRadius = cornerRadius
        }
        return TextView(this).apply {
            this.text = text
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(ACTION_TEXT)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isClickable = true
            isFocusable = true
            setPadding(
                (20 * density).toInt(),
                (14 * density).toInt(),
                (20 * density).toInt(),
                (14 * density).toInt()
            )
            this.background = RippleDrawable(
                ColorStateList.valueOf(RIPPLE_COLOR),
                background,
                null
            )
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        restartApp()
    }

    private fun restartApp() {
        runCatching {
            packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
                intent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                )
                startActivity(intent)
            }
        }
        finish()
        Process.killProcess(Process.myPid())
    }
}
