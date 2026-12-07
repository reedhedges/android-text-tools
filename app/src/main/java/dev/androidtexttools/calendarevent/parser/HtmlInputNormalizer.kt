package dev.androidtexttools.calendarevent.parser

import androidx.core.text.HtmlCompat

data class NormalizedInput(
    val plainText: String,
    val urls: List<String>,
    val titleHint: String?,
    val wasHtml: Boolean,
)

object HtmlInputNormalizer {
    private val anchorTagPattern = Regex(
        """<a\s+[^>]*href\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    /** Headings only — body `<b>` / link labels should not override plain-text title rules. */
    private val titleTagPattern = Regex(
        """<h[1-3][^>]*>(.*?)</h[1-3]>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    fun normalize(raw: String, isHtml: Boolean): NormalizedInput {
        if (!isHtml && !looksLikeHtml(raw)) {
            return NormalizedInput(
                plainText = TextPreparation.prepareForParsing(raw),
                urls = emptyList(),
                titleHint = null,
                wasHtml = false,
            )
        }
        val urls = mutableListOf<String>()
        val linkDisplays = mutableListOf<String>()
        var html = raw
        html = anchorTagPattern.replace(html) { match ->
            val url = decodeBasicEntities(match.groupValues[1].trim())
            val inner = decodeBasicEntities(stripInnerTags(match.groupValues[2])).trim()
            urls.add(url)
            val display = if (inner.isEmpty()) url else "$inner $url"
            val index = linkDisplays.size
            linkDisplays.add(display)
            "\uE000$index\uE000"
        }
        val titleHint = titleTagPattern.find(raw)?.let { m ->
            m.groupValues[1].let(::stripInnerTags).let(::decodeBasicEntities).trim()
        }?.takeIf { it.isNotEmpty() }
        var plain = htmlToPlain(html)
        linkDisplays.forEachIndexed { index, display ->
            plain = plain.replace("\uE000$index\uE000", display)
        }
        return NormalizedInput(
            plainText = TextPreparation.prepareForParsing(plain),
            urls = urls,
            titleHint = titleHint,
            wasHtml = true,
        )
    }

    private fun looksLikeHtml(raw: String): Boolean = Regex("""</?\w+""").containsMatchIn(raw)

    private fun stripInnerTags(fragment: String): String =
        fragment.replace(Regex("<[^>]+>"), " ")

    private fun htmlToPlain(html: String): String =
        try {
            HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT).toString()
        } catch (_: RuntimeException) {
            // JVM unit tests: android.text.Html is not mocked.
            stripTagsAndDecode(html)
        }

    private fun stripTagsAndDecode(html: String): String {
        var s = html
        s = s.replace(Regex("""(?i)<br\s*/?>"""), " ")
        s = s.replace(Regex("""(?i)</(?:p|div|li|tr|h[1-6])>"""), " ")
        s = decodeBasicEntities(
            s.replace(Regex("""<(?!(?:https?://|www\.))[^>]*>""", RegexOption.IGNORE_CASE), " "),
        )
        return s
    }

    private fun decodeBasicEntities(text: String): String =
        text
            .replace("&amp;", "&")
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
}