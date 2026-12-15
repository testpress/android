package `in`.testpress.testpress.ui.utils

import android.net.Uri
import android.text.Spanned
import android.text.SpannableStringBuilder
import android.text.style.URLSpan
import android.text.util.Linkify
import androidx.core.text.HtmlCompat
import java.util.Locale

/**
 * Renders announcement HTML with clickable links only for safe schemes (http, https, mailto, tel).
 * Remote content is not loaded.
 */
object AnnouncementHtmlRenderer {
    fun render(htmlFragment: String): CharSequence {
        val rendered = SpannableStringBuilder(
            HtmlCompat.fromHtml(htmlFragment, HtmlCompat.FROM_HTML_MODE_COMPACT)
        )

        val originalAnchorLinks = rendered.getSpans(0, rendered.length, URLSpan::class.java)
            .map { span ->
                UrlLink(
                    start = rendered.getSpanStart(span),
                    end = rendered.getSpanEnd(span),
                    url = span.url
                )
            }
        val safeAnchorLinks = originalAnchorLinks.mapNotNull { link ->
            safeUrl(link.url)?.let { link.copy(url = it) }
        }

        originalAnchorLinks.forEach { link ->
            rendered.getSpans(link.start, link.end, URLSpan::class.java)
                .filter { rendered.getSpanStart(it) == link.start && rendered.getSpanEnd(it) == link.end }
                .forEach(rendered::removeSpan)
        }

        Linkify.addLinks(rendered, Linkify.WEB_URLS)

        val plainTextLinks = rendered.getSpans(0, rendered.length, URLSpan::class.java)
            .mapNotNull { span ->
                val link = UrlLink(
                    start = rendered.getSpanStart(span),
                    end = rendered.getSpanEnd(span),
                    url = span.url
                )
                if (originalAnchorLinks.any { it.overlaps(link) }) null
                else safeUrl(link.url)?.let { link.copy(url = it) }
            }

        rendered.getSpans(0, rendered.length, URLSpan::class.java).forEach(rendered::removeSpan)
        safeAnchorLinks.forEach { link ->
            rendered.setSpan(URLSpan(link.url), link.start, link.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        plainTextLinks.forEach { link ->
            rendered.setSpan(URLSpan(link.url), link.start, link.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return rendered
    }

    private fun safeUrl(url: String): String? {
        val trimmedUrl = url.trim()
        val scheme = Uri.parse(trimmedUrl).scheme?.lowercase(Locale.ROOT) ?: return null
        return trimmedUrl.takeIf { scheme in ALLOWED_SCHEMES }
    }

    private data class UrlLink(val start: Int, val end: Int, val url: String) {
        fun overlaps(other: UrlLink): Boolean = start < other.end && other.start < end
    }

    private val ALLOWED_SCHEMES = setOf("http", "https", "mailto", "tel")
}
