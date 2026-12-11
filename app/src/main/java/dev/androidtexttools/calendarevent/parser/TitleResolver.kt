package dev.androidtexttools.calendarevent.parser

import dev.androidtexttools.calendarevent.parser.datetime.Meridiem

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

    private val weekdayName = """monday|tuesday|wednesday|thursday|friday|saturday|sunday"""
    private val monthName =
        """january|february|march|april|may|june|july|august|september|october|november|december|jan|feb|mar|apr|jun|jul|aug|sep|sept|oct|nov|dec"""

    /** Scheduling lead-ins that belong with the date span, not the title. */
    private val dateLeadInBeforeFragment = """(?:will\s+be\s+on|is\s+this|is\s+on|is\s+the|this)"""
    private val ordinalDayFragment = Regex("""(?i)^\d{1,2}(?:st|nd|rd|th)?$""")
    private val theOrdinalDayFragment = Regex("""(?i)^(?:on\s+)?the\s+\d{1,2}(?:st|nd|rd|th)?$""")
    private val meridiem = Meridiem.PATTERN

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
            remainder = removeDatetimeFragment(remainder, fragment)
        }
        location?.let { loc ->
            remainder = removeLocationFragment(remainder, loc)
        }
        remainder = remainder
            .replace(Regex("""(?i)\bis now scheduled\b.*"""), " ")
            .replace(Regex("""(?i)\bwhen:.*"""), " ")
            .replace(Regex("""(?i)\bwhere:.*"""), " ")
            .replace(Regex("""(?i)\bdate:\s*"""), " ")
            .replace(monthDayRangeWithYearInText, " ")
            .replace(Regex("""(?i)\bis the \d{1,2}(?:st|nd|rd|th)?\b"""), " ")
            .replace(Regex("""(?i)\bon the \d{1,2}(?:st|nd|rd|th)?\b"""), " ")
            .replace(Regex("""(?i)\bthe \d{1,2}(?:st|nd|rd|th)?\b"""), " ")
            .replace(Regex("""(?i)\b(?:tomorrow|today|tonight)\b"""), " ")
            .replace(Regex("""(?i)\b(?:will\s+be\s+on|is\s+this|is\s+on|is\s+the|this)\s+(?:$weekdayName)\b"""), " ")
            .replace(Regex("""(?i)\b(?:will\s+be\s+on|is\s+on|is\s+the|is\s+in\s+the)\b"""), " ")
            .replace(Regex("""(?i)\bis this\b"""), " ")
            .replace(
                Regex(
                    """(?i)\bon\s+(?:$weekdayName)(?:\s+around)?\s+\d{1,2}(?::\d{2})?(?:\s*$meridiem)?(?![a-zA-Z0-9])""",
                ),
                " ",
            )
            .replace(
                Regex(
                    """(?i)\bon\s+(?:$weekdayName)\s*,\s*(?:$monthName)\.?\s+\d{1,2}(?:st|nd|rd|th)?\s+at\s+[\d:]+(?:\s*$meridiem)?(?![a-zA-Z0-9])""",
                ),
                " ",
            )
            .replace(
                Regex(
                    """(?i)\b(?:$weekdayName)\s*,\s*(?:$monthName)\.?\s+\d{1,2}(?:st|nd|rd|th)?\b""",
                ),
                " ",
            )
            .replace(Regex("""(?i)\bon\s+(?:$weekdayName)\b"""), " ")
            .replace(Regex("""(?i)\b(?:$weekdayName)\b"""), " ")
            .replace(Regex("""(?i)\b(?:$monthName)\.?\s+\d{1,2}(?:st|nd|rd|th)?\b"""), " ")
            .replace(
                Regex("""(?i)\baround\s+\d{1,2}(?::\d{2})?(?:\s*$meridiem)?(?![a-zA-Z0-9])"""),
                " ",
            )
            .replace(
                Regex("""(?i)\bat\s+\d{1,2}(?::\d{2})?(?:\s*$meridiem)?(?![a-zA-Z0-9])"""),
                " ",
            )
            // Time + meridiem without "at"/"around" (e.g. "5 p.m").
            .replace(
                Regex("""(?i)(?<![a-zA-Z0-9])\d{1,2}(?::\d{2})?\s*$meridiem(?![a-zA-Z0-9])"""),
                " ",
            )
            // Leftover dotted meridiem only (avoid stripping the word "am" in prose).
            .replace(Regex("""(?i)(?<![a-zA-Z0-9])(?:a\.m\.?|p\.m\.?)(?![a-zA-Z0-9])"""), " ")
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

    private fun removeDatetimeFragment(text: String, fragment: String): String {
        val trimmed = fragment.trim()
        if (trimmed.isBlank()) return text
        val escaped = Regex.escape(trimmed)
        var out = text
        // Fragment may already include "on …" (NamedWeekday); still drop "is"/"will be" before it.
        if (trimmed.matches(Regex("""(?i)on\b.+"""))) {
            out = out.replace(Regex("""(?i)\b(?:will\s+be|is)\s+$escaped\b"""), " ")
        }
        // "is the 14th" when match is "the 14th" or "on the 14th".
        if (theOrdinalDayFragment.matches(trimmed)) {
            out = out.replace(Regex("""(?i)\bis\s+$escaped\b"""), " ")
        }
        // "is the 14th" when match is bare "14th".
        if (ordinalDayFragment.matches(trimmed)) {
            out = out.replace(Regex("""(?i)\b(?:is\s+the|the|on\s+the)\s+$escaped\b"""), " ")
        }
        out = out.replace(Regex("""(?i)\b(?:$dateLeadInBeforeFragment)\s+$escaped\b"""), " ")
        out = out.replace(Regex("""(?i)\b$escaped\b"""), " ")
        return out
    }

    private fun removeLocationFragment(text: String, location: String): String {
        val trimmed = location.trim()
        if (trimmed.isBlank()) return text
        val escaped = Regex.escape(trimmed)
        var out = text
        out = out.replace(Regex("""(?i)\bis\s+in\s+the\s+$escaped\b"""), " ")
        out = out.replace(Regex("""(?i)\bin\s+the\s+$escaped\b"""), " ")
        out = out.replace(trimmed, " ")
        return out
    }

    private fun finish(raw: String): String = CalendarTitle.format(raw)
}