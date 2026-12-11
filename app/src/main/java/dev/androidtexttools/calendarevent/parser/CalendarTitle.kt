package dev.androidtexttools.calendarevent.parser

import dev.androidtexttools.calendarevent.parser.datetime.Meridiem

/** Limits for [CalendarContract.Events.TITLE] pre-fill (Calendar apps may impose their own caps). */
object CalendarTitle {
    const val MAX_LENGTH: Int = 80

    private val weekdayName = """monday|tuesday|wednesday|thursday|friday|saturday|sunday"""
    private val monthName =
        """january|february|march|april|may|june|july|august|september|october|november|december"""

    private val trailingSchedulingClause = Regex(
        """(?i),?\s*on\s+(?:$weekdayName)\b.*$""",
    )
    private val trailingTimePhrase = Regex(
        """(?i)\s+(?:at|around)\s+\d{1,2}(?::\d{2})?(?:\s*${Meridiem.PATTERN})?(?![a-zA-Z0-9]).*$""",
    )
    private val trailingMeridiem = Regex(
        """(?i)\s+${Meridiem.PATTERN}(?![a-zA-Z0-9])\s*[.!]?$""",
    )
    private val trailingClockWithMeridiem = Regex(
        """(?i)\s+\d{1,2}(?::\d{2})?\s*${Meridiem.PATTERN}(?![a-zA-Z0-9]).*$""",
    )
    private val trailingWeekdayDatePhrase = Regex(
        """(?i)\s*-?\s*(?:$weekdayName)\s*,\s*(?:$monthName)\s+\d{1,2}(?:st|nd|rd|th)?\b.*$""",
    )
    private val trailingMonthDayPhrase = Regex(
        """(?i)\s*-?\s*(?:$monthName)\s+\d{1,2}(?:st|nd|rd|th)?\b.*$""",
    )
    private val trailingWeekdayPhrase = Regex(
        """(?i)\s+on\s+(?:$weekdayName)\b.*$""",
    )
    private val trailingDateLeadIn = Regex(
        """(?i)\s+(?:will\s+be\s+on|will\s+be|is\s+in\s+the|is\s+this|is\s+the|is\s+on|this|is)\s*$""",
    )
    /** Dangling scheduling prepositions only — not e.g. trailing "in" in "check in". */
    private val trailingConnectorWord = Regex(
        """(?i)\s+(?:at|on|around)\s*$""",
    )

    fun format(raw: String, maxLength: Int = MAX_LENGTH): String = truncate(polish(raw), maxLength)

    /** Drop dangling prepositions, commas, and scheduling fragments not meant for the title. */
    fun polish(title: String): String {
        var t = title.trim().replace(Regex("""\s+"""), " ")
        t = t.replace(trailingSchedulingClause, "")
        t = t.replace(trailingTimePhrase, "")
        t = t.replace(trailingClockWithMeridiem, "")
        t = t.replace(trailingMeridiem, "")
        t = t.replace(trailingWeekdayDatePhrase, "")
        t = t.replace(trailingMonthDayPhrase, "")
        t = t.replace(trailingWeekdayPhrase, "")
        t = t.replace(trailingDateLeadIn, "")
        repeat(4) {
            val next = t
                .replace(trailingTimePhrase, "")
                .replace(trailingClockWithMeridiem, "")
                .replace(trailingMeridiem, "")
                .replace(trailingWeekdayDatePhrase, "")
                .replace(trailingMonthDayPhrase, "")
                .replace(trailingDateLeadIn, "")
                .replace(trailingConnectorWord, "")
                .trimEnd(',', '.', ';', '!', ' ', '-', '—', ':')
            if (next == t) return@repeat
            t = next
        }
        t = t.replace(',', ' ').replace(Regex("""\s+"""), " ").trim()
        return t
    }

    fun truncate(title: String, maxLength: Int = MAX_LENGTH): String {
        val normalized = title.trim().replace(Regex("""\s+"""), " ")
        if (normalized.length <= maxLength) return normalized
        val ellipsis = "…"
        val limit = maxLength - ellipsis.length
        val cut = normalized.substring(0, limit.coerceAtLeast(1))
        val lastSpace = cut.lastIndexOf(' ')
        val base = if (lastSpace > limit / 2) cut.substring(0, lastSpace) else cut
        return base.trimEnd('.', ',', ';', ' ') + ellipsis
    }
}