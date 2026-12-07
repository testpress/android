package `in`.testpress.testpress.util

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import `in`.testpress.testpress.BuildConfig
import `in`.testpress.testpress.R

/**
 * UI helper for viewing, sharing, or copying collected diagnostic logs without leaking an Activity context.
 */
object DebugLogShareHelper {

    @JvmStatic
    fun showLogsDialog(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) {
            return
        }
        val logText = DebugLogManager.getLogText().ifBlank {
            activity.getString(R.string.debug_logs_unavailable)
        }
        val padding = activity.resources.getDimensionPixelSize(R.dimen.debug_logs_dialog_padding)
        val scrollView = ScrollView(activity).apply {
            setPadding(padding, padding, padding, padding)
        }
        val textView = TextView(activity).apply {
            text = logText
            typeface = Typeface.MONOSPACE
            textSize = 11f
            setTextColor(ContextCompat.getColor(activity, R.color.black))
            setTextIsSelectable(true)
        }
        scrollView.addView(textView)
        scrollView.post { scrollView.fullScroll(ScrollView.FOCUS_DOWN) }

        AlertDialog.Builder(activity)
            .setTitle(R.string.debug_logs_dialog_title)
            .setView(scrollView)
            .setPositiveButton(R.string.share_debug_logs) { _, _ ->
                shareLogs(activity)
            }
            .setNeutralButton(R.string.copy_debug_logs) { _, _ ->
                copyLogsToClipboard(activity)
            }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    @JvmStatic
    fun shareLogs(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) {
            return
        }
        val appContext = activity.applicationContext
        DebugLogManager.prepareLogFileAsync(appContext) { file ->
            if (activity.isFinishing || activity.isDestroyed) {
                return@prepareLogFileAsync
            }
            val fallbackText = DebugLogManager.getLogText()
            if ((file == null || !file.exists() || file.length() == 0L) && fallbackText.isBlank()) {
                Toast.makeText(activity, R.string.debug_logs_unavailable, Toast.LENGTH_SHORT).show()
                return@prepareLogFileAsync
            }

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_SUBJECT, activity.getString(R.string.share_debug_logs_subject))
                if (file != null && file.exists() && file.length() > 0L) {
                    val authority = "${BuildConfig.APPLICATION_ID}.fileprovider"
                    val uri = FileProvider.getUriForFile(activity, authority, file)
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, fallbackText.takeLast(3500))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } else {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, fallbackText)
                }
            }

            activity.startActivity(
                Intent.createChooser(shareIntent, activity.getString(R.string.share_debug_logs))
            )
        }
    }

    @JvmStatic
    fun copyLogsToClipboard(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) {
            return
        }
        val logText = DebugLogManager.getLogText()
        if (logText.isBlank()) {
            Toast.makeText(activity, R.string.debug_logs_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(
            ClipData.newPlainText(activity.getString(R.string.share_debug_logs_subject), logText)
        )
        Toast.makeText(activity, R.string.debug_logs_copied, Toast.LENGTH_SHORT).show()
    }
}
