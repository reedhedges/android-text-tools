package dev.androidtexttools.calendarevent.parser

internal data class MaskedText(
    val text: String,
    val placeholder: Char = '\uFFFC',
)

internal object SpanMasker {
    private val urlPattern = Regex("""https?://\S+|<https?://[^>]+>""")
    private val phonePattern = Regex("""(?<!\d)(\d{3}[-.\s]?\d{3}[-.\s]?\d{4})(?!\d)""")
    private val bareUrlPattern = Regex("""\b(?:https?://|www\.)\S+""")

    fun maskForDatetime(text: String): MaskedText {
        val chars = text.toCharArray()
        maskMatches(chars, urlPattern)
        maskMatches(chars, bareUrlPattern)
        maskMatches(chars, phonePattern)
        return MaskedText(String(chars))
    }

    private fun maskMatches(chars: CharArray, pattern: Regex) {
        pattern.findAll(String(chars)).forEach { match ->
            for (i in match.range) {
                if (i in chars.indices) chars[i] = '\uFFFC'
            }
        }
    }
}