package `in`.testpress.testpress.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import `in`.testpress.testpress.R
import `in`.testpress.testpress.ui.SplashScreenActivity

/**
 * Attaches an unobtrusive diagnostic "Logs" button to every Activity's content root
 * so testers and users can inspect or share captured device logs on any screen.
 */
object DebugLogOverlay {

    private const val OVERLAY_TAG = "testpress_debug_logs_overlay"

    fun attach(activity: Activity) {
        if (activity is SplashScreenActivity || activity.isFinishing || activity.isDestroyed) {
            return
        }
        val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (contentRoot.findViewWithTag<TextView>(OVERLAY_TAG) != null) {
            return
        }

        val res = activity.resources
        val hPad = res.getDimensionPixelSize(R.dimen.debug_logs_button_padding_horizontal)
        val vPad = res.getDimensionPixelSize(R.dimen.debug_logs_button_padding_vertical)
        val marginEnd = res.getDimensionPixelSize(R.dimen.debug_logs_button_margin_end)
        val marginBottom = res.getDimensionPixelSize(R.dimen.debug_logs_button_margin_bottom)

        val pillBackground = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 999f
            setColor(ContextCompat.getColor(activity, R.color.primary))
        }

        val logsPill = TextView(activity).apply {
            tag = OVERLAY_TAG
            text = activity.getString(R.string.view_debug_logs)
            textSize = 12f
            setTextColor(ContextCompat.getColor(activity, R.color.white))
            background = pillBackground
            alpha = 0.9f
            elevation = 8f
            setPadding(hPad, vPad, hPad, vPad)
            setOnClickListener { view ->
                val hostActivity = unwrapActivity(view.context) ?: return@setOnClickListener
                DebugLogShareHelper.showLogsDialog(hostActivity)
            }
        }

        val layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.END
        ).apply {
            this.marginEnd = marginEnd
            bottomMargin = marginBottom
        }

        contentRoot.addView(logsPill, layoutParams)
    }

    private fun unwrapActivity(context: Context?): Activity? {
        var current = context
        while (current is ContextWrapper) {
            if (current is Activity) {
                return current
            }
            current = current.baseContext
        }
        return current as? Activity
    }
}
