package dev.androidtexttools.calendarevent.parser

/** Limits for [CalendarContract.Events.TITLE] pre-fill (Calendar apps may impose their own caps). */
object CalendarTitle {
    const val MAX_LENGTH: Int = 80

    private val trailingSchedulingClause = Regex(
        """(?i),?\s*on\s+(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b.*$""",
    )
    private val trailingTimePhrase = Regex(
        """(?i)\s+(?:at|around)\s+\d{1,2}(?::\d{2})?\s*(?:am|pm)?\b.*$""",
    )
    private val trailingWeekdayPhrase = Regex(
        """(?i)\s+on\s+(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b.*$""",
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
        t = t.replace(trailingWeekdayPhrase, "")
        repeat(4) {
            val next = t.replace(trailingConnectorWord, "").trimEnd(',', '.', ';', '!', ' ', '-', '—', ':')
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