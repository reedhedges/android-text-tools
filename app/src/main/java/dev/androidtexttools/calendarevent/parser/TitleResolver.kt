package dev.androidtexttools.calendarevent.parser

internal object TitleResolver {
    private val boilerplate = setOf(
        "now on sale!",
        "tickets for these performances are very limited!",
        "performances:",
        "reserve tickets here for show pairing 1:",
    )

    fun resolve(
        fullText: String,
        explicitTitle: String?,
        labelTitle: String?,
        titleHint: String?,
        datetimeMatchText: String?,
        location: String?,
    ): String {
        explicitTitle?.takeIf { it.isNotBlank() }?.let { return it.trim() }
        labelTitle?.takeIf { it.isNotBlank() }?.let { return it.trim() }
        titleHint?.takeIf { it.isNotBlank() }?.let { return it.trim() }

        val isComing = Regex("""(?i)^(.+?)\s+is coming\b""").find(fullText.trim())
        if (isComing != null) {
            return isComing.groupValues[1].trim()
        }

        val firstLineTitle = fullText.lineSequence()
            .map { it.trim() }
            .firstOrNull { line ->
                line.isNotEmpty() && boilerplate.none { line.equals(it, ignoreCase = true) } &&
                    !Regex("""(?i)^(monday|tuesday|wednesday|thursday|friday|saturday|sunday).+@\s*\d""").containsMatchIn(line) &&
                    !Regex("""(?i)^[A-Za-z]{3,9}\s+\d{1,2}-\d{1,2}""").containsMatchIn(line)
            }
        if (firstLineTitle != null && fullText.lineSequence().count { it.isNotBlank() } > 1) {
            if (firstLineTitle.length <= 80) return firstLineTitle
        }

        var remainder = fullText
        datetimeMatchText?.let { fragment ->
            remainder = remainder.replace(fragment, " ")
        }
        location?.let { loc ->
            remainder = remainder.replace(loc, " ")
        }
        remainder = remainder
            .replace(Regex("""(?i)\bwhen:.*"""), " ")
            .replace(Regex("""(?i)\bwhere:.*"""), " ")
            .replace(Regex("""(?i)\bdate:\s*"""), " ")
            .replace(Regex("""(?i)\bon the \d{1,2}(?:st|nd|rd|th)?\b"""), " ")
            .replace(Regex("""(?i)\b(?:tomorrow|today|tonight)\b"""), " ")
            .replace(Regex("""(?i)\bat\s+\d{1,2}(?::\d{2})?\s*(?:am|pm)?\b"""), " ")
            .replace(Regex("""(?i)\bin\s+room\s+[\w\d]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.', '-', '—', ' ')
        if (remainder.length >= 3 && remainder.length <= 120) {
            return remainder
        }
        return "New event"
    }
}