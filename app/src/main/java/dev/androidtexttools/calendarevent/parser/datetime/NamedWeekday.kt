package dev.androidtexttools.calendarevent.parser.datetime

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

internal object NamedWeekday {
    private val onWeekdayPattern = Regex(
        """(?i)\bon\s+(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b""",
    )
    private val monthDayExplicitPattern = Regex(
        """(?i)\b(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\.?\s+\d{1,2}""",
    )
    private val weekdayCommaMonthPattern = Regex(
        """(?i)\b(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)\s*,\s*(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)""",
    )

    fun appliesTo(text: String): Boolean {
        if (!onWeekdayPattern.containsMatchIn(text)) return false
        if (monthDayExplicitPattern.containsMatchIn(text)) return false
        if (weekdayCommaMonthPattern.containsMatchIn(text)) return false
        if (ordinalDayOfMonthPattern.containsMatchIn(text)) return false
        return true
    }

    fun onWeekdayMatch(text: String): MatchResult? = onWeekdayPattern.find(text)

    fun weekdayInText(text: String): DayOfWeek? {
        val name = onWeekdayMatch(text)?.groupValues?.get(1) ?: return null
        return parseDay(name)
    }

    /** Next [target] on or after [reference] (same day counts). */
    fun nextOnOrAfter(reference: LocalDate, target: DayOfWeek): LocalDate {
        for (offset in 0..7) {
            val candidate = reference.plus(offset, DateTimeUnit.DAY)
            if (candidate.dayOfWeek == target) return candidate
        }
        error("No $target within a week of $reference")
    }

    private fun parseDay(name: String): DayOfWeek? = when (name.lowercase()) {
        "monday" -> DayOfWeek.MONDAY
        "tuesday" -> DayOfWeek.TUESDAY
        "wednesday" -> DayOfWeek.WEDNESDAY
        "thursday" -> DayOfWeek.THURSDAY
        "friday" -> DayOfWeek.FRIDAY
        "saturday" -> DayOfWeek.SATURDAY
        "sunday" -> DayOfWeek.SUNDAY
        else -> null
    }
}