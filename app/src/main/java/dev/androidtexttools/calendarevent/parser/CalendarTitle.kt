package dev.androidtexttools.calendarevent.parser

import dev.androidtexttools.calendarevent.CalendarEventDebugLog
import dev.androidtexttools.calendarevent.parser.datetime.Meridiem
import dev.androidtexttools.calendarevent.parser.datetime.TimeZoneInText

/** Limits for [CalendarContract.Events.TITLE] pre-fill (Calendar apps may impose their own caps). */
object CalendarTitle {
    const val MAX_LENGTH: Int = 80

    private val weekdayName = """monday|tuesday|wednesday|thursday|friday|saturday|sunday"""
    private val monthName =
        """january|february|march|april|may|june|july|august|september|october|november|december|jan|feb|mar|apr|jun|jul|aug|sep|sept|oct|nov|dec"""
    private val zoneAbbr = TimeZoneInText.ABBREVIATION_PATTERN
    private val optionalZone = """(?:\s+(?:$zoneAbbr)(?![a-zA-Z0-9]))?"""

    private val trailingSchedulingClause = Regex(
        """(?i),?\s*(?:on|for)\s+(?:$weekdayName)\b.*$""",
    )
    private val trailingTimePhrase = Regex(
        """(?i)\s+(?:at|around)\s+\d{1,2}(?::\d{2})?(?:\s*${Meridiem.PATTERN})?(?![a-zA-Z0-9])$optionalZone.*$""",
    )
    private val trailingMeridiem = Regex(
        """(?i)\s+${Meridiem.PATTERN}(?![a-zA-Z0-9])$optionalZone\s*[.!]?$""",
    )
    /** e.g. " from 5-6 p.m." / " 4-6pm" — both ends of the span, not only the last clock. */
    private val trailingTimeRangePhrase = Regex(
        """(?i)\s+(?:from\s+)?\d{1,2}(?::\d{2})?\s*-\s*\d{1,2}(?::\d{2})?\s*${Meridiem.PATTERN}(?![a-zA-Z0-9])$optionalZone.*$""",
    )
    private val trailingClockWithMeridiem = Regex(
        """(?i)\s+\d{1,2}(?::\d{2})?\s*${Meridiem.PATTERN}(?![a-zA-Z0-9])$optionalZone.*$""",
    )
    private val trailingWeekdayDatePhrase = Regex(
        """(?i)\s*-?\s*(?:(?:on|for)\s+)?(?:$weekdayName)\s*,\s*(?:$monthName)\.?\s+\d{1,2}(?:st|nd|rd|th)?\b.*$""",
    )
    private val trailingMonthDayPhrase = Regex(
        """(?i)\s*-?\s*(?:(?:on|for)\s+)?(?:$monthName)\.?\s+\d{1,2}(?:st|nd|rd|th)?\b.*$""",
    )
    private val trailingWeekdayPhrase = Regex(
        """(?i)\s+(?:on|for)\s+(?:$weekdayName)\b.*$""",
    )
    private val trailingDateLeadIn = Regex(
        """(?i)\s+(?:will\s+be\s+on|will\s+be|is\s+in\s+the|is\s+this|is\s+the|is\s+on|this|is)\s*$""",
    )
    /** Dangling scheduling prepositions only — not e.g. trailing "in" in "check in". */
    private val trailingConnectorWord = Regex(
        """(?i)\s+(?:at|on|around|from|for)\s*$""",
    )

    fun format(raw: String, maxLength: Int = MAX_LENGTH): String {
        val polished = polish(raw)
        val truncated = truncate(polished, maxLength)
        if (truncated != polished) {
            CalendarEventDebugLog.d("title polish: truncated to $maxLength chars → \"$truncated\"")
        }
        return truncated
    }

    /** Drop dangling prepositions, commas, and scheduling fragments not meant for the title. */
    fun polish(title: String): String {
        val original = title.trim()
        var t = UrlIdentifier.stripAll(original).replace(Regex("""\s+"""), " ")
        if (t != original.replace(Regex("""\s+"""), " ")) {
            CalendarEventDebugLog.d("title polish: strip urls")
        }
        t = applyPolishStep(t, "trailing on/for weekday clause", trailingSchedulingClause)
        t = applyPolishStep(t, "trailing time range", trailingTimeRangePhrase)
        t = applyPolishStep(t, "trailing at/around time", trailingTimePhrase)
        t = applyPolishStep(t, "trailing clock+meridiem", trailingClockWithMeridiem)
        t = applyPolishStep(t, "trailing meridiem", trailingMeridiem)
        t = applyPolishStep(t, "trailing weekday+date", trailingWeekdayDatePhrase)
        t = applyPolishStep(t, "trailing month+day", trailingMonthDayPhrase)
        t = applyPolishStep(t, "trailing on/for weekday", trailingWeekdayPhrase)
        t = applyPolishStep(t, "trailing date lead-in", trailingDateLeadIn)
        repeat(4) {
            val before = t
            val next = t
                .replace(trailingTimeRangePhrase, "")
                .replace(trailingTimePhrase, "")
                .replace(trailingClockWithMeridiem, "")
                .replace(trailingMeridiem, "")
                .replace(trailingWeekdayDatePhrase, "")
                .replace(trailingMonthDayPhrase, "")
                .replace(trailingDateLeadIn, "")
                .replace(trailingConnectorWord, "")
                .trimEnd(',', '.', ';', '!', ' ', '-', '—', ':')
            if (next == t) return@repeat
            CalendarEventDebugLog.d("title polish: trailing cleanup pass \"$before\" → \"$next\"")
            t = next
        }
        val beforeZones = t
        t = TimeZoneInText.stripAbbreviations(t)
        if (t != beforeZones) {
            CalendarEventDebugLog.d("title polish: strip timezone abbreviations")
        }
        t = t.replace(',', ' ').replace(Regex("""\s+"""), " ").trim()
        if (t != original.replace(Regex("""\s+"""), " ").trim()) {
            CalendarEventDebugLog.d("title polish: \"$original\" → \"$t\"")
        }
        return t
    }

    private fun applyPolishStep(input: String, label: String, pattern: Regex): String {
        val next = input.replace(pattern, "")
        if (next != input) {
            CalendarEventDebugLog.d("title polish: strip $label")
        }
        return next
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