package dev.androidtexttools.calendarevent.parser.datetime

import kotlinx.datetime.LocalDate

/**
 * Finds a tight calendar-date token in free text (month + day + optional year / weekday),
 * without consuming following prose or clock times.
 */
internal object CalendarDateInText {
    data class Match(
        val date: LocalDate,
        val matchedText: String,
        val range: IntRange,
        val hasYear: Boolean,
    )

    private val month =
        """january|february|march|april|may|june|july|august|september|october|november|december|jan|feb|mar|apr|jun|jul|aug|sep|sept|oct|nov|dec"""
    private val weekday =
        """monday|tuesday|wednesday|thursday|friday|saturday|sunday"""

    /** e.g. "Saturday, December 12, 2026" / "December 12, 2026!" */
    private val weekdayMonthDayYear = Regex(
        """(?i)\b(?:(?:$weekday)\s*,\s*)?($month)\.?\s+(\d{1,2})(?:st|nd|rd|th)?,\s*((?:19|20)\d{2})\b\s*[!.]?""",
    )

    /** e.g. "December 12 2026" without comma */
    private val monthDayYear = Regex(
        """(?i)\b($month)\.?\s+(\d{1,2})(?:st|nd|rd|th)?\s+((?:19|20)\d{2})\b\s*[!.]?""",
    )

    /** e.g. "Nov. 29th" / "March 10" without year */
    private val monthDay = Regex(
        """(?i)\b(?:(?:$weekday)\s*,\s*)?($month)\.?\s+(\d{1,2})(?:st|nd|rd|th)?\b""",
    )

    /** e.g. 12/20/2026 */
    private val numericSlash = Regex(
        """\b(\d{1,2})/(\d{1,2})/((?:19|20)\d{2})\b""",
    )

    fun find(text: String, referenceYear: Int): Match? {
        weekdayMonthDayYear.find(text)?.let { match ->
            val monthNum = parseMonth(match.groupValues[1]) ?: return@let
            val day = match.groupValues[2].toIntOrNull() ?: return@let
            val year = match.groupValues[3].toIntOrNull() ?: return@let
            val date = safeDate(year, monthNum, day) ?: return@let
            return Match(date, match.value, match.range, hasYear = true)
        }
        monthDayYear.find(text)?.let { match ->
            val monthNum = parseMonth(match.groupValues[1]) ?: return@let
            val day = match.groupValues[2].toIntOrNull() ?: return@let
            val year = match.groupValues[3].toIntOrNull() ?: return@let
            val date = safeDate(year, monthNum, day) ?: return@let
            return Match(date, match.value, match.range, hasYear = true)
        }
        numericSlash.find(text)?.let { match ->
            val monthNum = match.groupValues[1].toIntOrNull() ?: return@let
            val day = match.groupValues[2].toIntOrNull() ?: return@let
            val year = match.groupValues[3].toIntOrNull() ?: return@let
            val date = safeDate(year, monthNum, day) ?: return@let
            return Match(date, match.value, match.range, hasYear = true)
        }
        monthDay.find(text)?.let { match ->
            val monthNum = parseMonth(match.groupValues[1]) ?: return@let
            val day = match.groupValues[2].toIntOrNull() ?: return@let
            val date = safeDate(referenceYear, monthNum, day)
                ?: safeDate(referenceYear + 1, monthNum, day)
                ?: return@let
            return Match(date, match.value, match.range, hasYear = false)
        }
        return null
    }

    private fun parseMonth(token: String): Int? = when (token.lowercase().removeSuffix(".").take(3)) {
        "jan" -> 1
        "feb" -> 2
        "mar" -> 3
        "apr" -> 4
        "may" -> 5
        "jun" -> 6
        "jul" -> 7
        "aug" -> 8
        "sep" -> 9
        "oct" -> 10
        "nov" -> 11
        "dec" -> 12
        else -> null
    }

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? =
        runCatching { LocalDate(year, month, day) }.getOrNull()
}
