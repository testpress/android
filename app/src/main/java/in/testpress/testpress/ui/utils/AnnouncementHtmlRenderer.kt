package `in`.testpress.testpress.ui.utils

import android.text.SpannableStringBuilder
import android.text.style.URLSpan
import androidx.core.text.HtmlCompat

/**
 * Renders announcement HTML with hyperlinks as plain text.
 * Remote content is not loaded.
 */
object AnnouncementHtmlRenderer {
    fun render(htmlFragment: String): CharSequence {
        val rendered = SpannableStringBuilder(
            HtmlCompat.fromHtml(htmlFragment, HtmlCompat.FROM_HTML_MODE_COMPACT)
        )
        rendered.getSpans(0, rendered.length, URLSpan::class.java).forEach(rendered::removeSpan)
        return rendered
    }
}
