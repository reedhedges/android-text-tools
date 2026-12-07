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
    private val titleTagPattern = Regex(
        """<h[1-3][^>]*>(.*?)</h[1-3]>|<(?:b|strong)[^>]*>(.*?)</(?:b|strong)>""",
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
        var html = raw
        html = anchorTagPattern.replace(html) { match ->
            val url = match.groupValues[1].trim()
            val inner = decodeBasicEntities(stripInnerTags(match.groupValues[2])).trim()
            urls.add(url)
            if (inner.isEmpty()) {
                "<$url>"
            } else {
                "$inner <$url>"
            }
        }
        val titleHint = titleTagPattern.find(raw)?.let { m ->
            (m.groupValues[1].ifEmpty { m.groupValues[2] }).let(::stripInnerTags).let(::decodeBasicEntities).trim()
        }?.takeIf { it.isNotEmpty() }
        val plain = htmlToPlain(html)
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

    private fun stripTagsAndDecode(html: String): String =
        decodeBasicEntities(html.replace(Regex("<[^>]+>"), " "))

    private fun decodeBasicEntities(text: String): String =
        text
            .replace("&amp;", "&")
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
}