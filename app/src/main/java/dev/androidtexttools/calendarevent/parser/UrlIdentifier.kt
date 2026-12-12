package dev.androidtexttools.calendarevent.parser

internal object UrlIdentifier {
    private val urlPattern = Regex("""https?://[^\s<>]+|www\.[^\s<>]+""")

    fun findAll(text: String): List<String> {
        return urlPattern.findAll(text).map { it.value.trimEnd('.', ',', ';') }.distinct().toList()
    }

    /** Removes http(s) and www URLs from text (for titles; description keeps them). */
    fun stripAll(text: String): String =
        urlPattern.replace(text, " ").replace(Regex("""\s+"""), " ").trim()
}