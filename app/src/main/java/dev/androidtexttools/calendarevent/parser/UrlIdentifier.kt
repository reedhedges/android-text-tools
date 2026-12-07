package dev.androidtexttools.calendarevent.parser

internal object UrlIdentifier {
    private val urlPattern = Regex("""https?://[^\s<>]+|www\.[^\s<>]+""")

    fun findAll(text: String): List<String> {
        return urlPattern.findAll(text).map { it.value.trimEnd('.', ',', ';') }.distinct().toList()
    }
}