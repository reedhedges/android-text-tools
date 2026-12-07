package dev.androidtexttools.calendarevent.parser.datetime

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * Matches English phrases like "on the 7th", "the 12th".
 */
internal val ordinalDayOfMonthPattern =
    Regex("""(?i)\b(?:on )?the (\d{1,2})(?:st|nd|rd|th)?\b""")

internal object OrdinalDayOfMonth {
    /**
     * Next calendar date **on or after** [reference] whose day-of-month equals [dayOfMonth] (1–31).
     * Months where that day does not exist (e.g. 31 in February) are skipped.
     */
    fun nextOnOrAfter(reference: LocalDate, dayOfMonth: Int): LocalDate {
        require(dayOfMonth in 1..31) { "dayOfMonth must be 1..31" }
        for (monthOffset in 0..36) {
            val anchor = if (monthOffset == 0) reference else reference.plus(monthOffset, DateTimeUnit.MONTH)
            val candidate = safeDate(anchor.year, anchor.monthNumber, dayOfMonth) ?: continue
            if (candidate >= reference) {
                return candidate
            }
        }
        error("No future date found for day-of-month $dayOfMonth")
    }

    fun dayFromText(text: String): Int? =
        ordinalDayOfMonthPattern.find(text)?.groupValues?.get(1)?.toIntOrNull()

    fun containsPattern(text: String): Boolean =
        ordinalDayOfMonthPattern.containsMatchIn(text)

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? =
        runCatching { LocalDate(year, month, day) }.getOrNull()
}