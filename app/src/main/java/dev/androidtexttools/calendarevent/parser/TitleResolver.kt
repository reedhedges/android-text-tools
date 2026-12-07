package dev.androidtexttools.calendarevent.parser

internal object TitleResolver {
    private val boilerplate = setOf(
        "now on sale!",
        "tickets for these performances are very limited!",
        "performances:",
        "reserve tickets here for show pairing 1:",
    )

    /** Text before ", on Monday, November …" / ", on Monday at …" style scheduling clauses. */
    private val leadingClauseBeforeOnWeekday = Regex(
        """(?is)^(.+?),\s*on\s+(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b""",
    )

    /** Promo copy where the real title is the line before "NOW ON SALE!" (newlines often collapsed to spaces). */
    private val titleBeforeNowOnSale = Regex("""(?is)^(.+?)\s+now on sale!(?=\s|$)""")

    private val monthDayRangeWithYearInText = Regex(
        """(?i)\b[A-Za-z]{3,9}\s+\d{1,2}-\d{1,2},\s*\d{4}\b""",
    )

    fun resolve(
        fullText: String,
        explicitTitle: String?,
        labelTitle: String?,
        titleHint: String?,
        datetimeMatchText: String?,
        location: String?,
    ): String {
        explicitTitle?.takeIf { it.isNotBlank() }?.let { return finish(it) }
        labelTitle?.takeIf { it.isNotBlank() }?.let { return finish(it) }

        leadingClauseBeforeOnWeekday.find(fullText.trim())?.let { match ->
            val prefix = match.groupValues[1].trim()
            if (prefix.length >= 8) return finish(prefix)
        }

        titleBeforeNowOnSale.find(fullText.trim())?.let { match ->
            val prefix = match.groupValues[1].trim()
            if (prefix.length >= 3) return finish(prefix)
        }

        titleHint?.takeIf { it.isNotBlank() }?.let { return finish(it) }

        val isComing = Regex("""(?i)^(.+?)\s+is coming\b""").find(fullText.trim())
        if (isComing != null) {
            return finish(isComing.groupValues[1].trim())
        }

        val firstLineTitle = fullText.lineSequence()
            .map { it.trim() }
            .firstOrNull { line ->
                line.isNotEmpty() && boilerplate.none { line.equals(it, ignoreCase = true) } &&
                    !Regex("""(?i)^(monday|tuesday|wednesday|thursday|friday|saturday|sunday).+@\s*\d""").containsMatchIn(line) &&
                    !Regex("""(?i)^[A-Za-z]{3,9}\s+\d{1,2}-\d{1,2}""").containsMatchIn(line)
            }
        if (firstLineTitle != null && fullText.lineSequence().count { it.isNotBlank() } > 1) {
            if (firstLineTitle.length <= CalendarTitle.MAX_LENGTH) return finish(firstLineTitle)
        }

        var remainder = fullText
        datetimeMatchText?.let { fragment ->
            remainder = remainder.replace(fragment, " ")
        }
        location?.let { loc ->
            remainder = remainder.replace(loc, " ")
        }
        remainder = remainder
            .replace(Regex("""(?i)\bis now scheduled\b.*"""), " ")
            .replace(Regex("""(?i)\bwhen:.*"""), " ")
            .replace(Regex("""(?i)\bwhere:.*"""), " ")
            .replace(Regex("""(?i)\bdate:\s*"""), " ")
            .replace(monthDayRangeWithYearInText, " ")
            .replace(Regex("""(?i)\bon the \d{1,2}(?:st|nd|rd|th)?\b"""), " ")
            .replace(Regex("""(?i)\b(?:tomorrow|today|tonight)\b"""), " ")
            .replace(
                Regex(
                    """(?i)\bon\s+(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)(?:\s+around)?\s+\d{1,2}(?::\d{2})?\s*(?:am|pm)?\b""",
                ),
                " ",
            )
            .replace(Regex("""(?i)\bon\s+(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b"""), " ")
            .replace(Regex("""(?i)\bon\s+(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)\s*,\s*(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\s+\d{1,2}\s+at\s+[\d:]+\s*(?:am|pm)?"""), " ")
            .replace(Regex("""(?i)\baround\s+\d{1,2}(?::\d{2})?\s*(?:am|pm)?\b"""), " ")
            .replace(Regex("""(?i)\bat\s+\d{1,2}(?::\d{2})?\s*(?:am|pm)?\b"""), " ")
            .replace(Regex("""(?i)\bin\s+room\s+[\w\d]+"""), " ")
            .replace(Regex("""(?i)\bcall\s+[\w.]+\s+at\s+\d{3}[-.\s]?\d{3}[-.\s]?\d{4}\b.*"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.', '-', '—', ' ')
        if (remainder.length >= 3) {
            return finish(remainder)
        }
        return "New event"
    }

    private fun finish(raw: String): String = CalendarTitle.format(raw)
}