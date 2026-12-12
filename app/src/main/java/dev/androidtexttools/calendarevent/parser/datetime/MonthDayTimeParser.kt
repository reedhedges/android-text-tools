package dev.androidtexttools.calendarevent.parser.datetime

import dev.androidtexttools.calendarevent.parser.ParseOptions
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toLocalDateTime

/**
 * Parses phrases like "Sunday Nov. 29th 4-6pm" (month + day without year, optional weekday, optional time range).
 */
internal object MonthDayTimeParser {
    private val monthDayPattern = Regex(
        """(?i)\b(?:(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\s+)?([a-z]{3,9})\.?\s+(\d{1,2})(?:st|nd|rd|th)?\b""",
    )
    private val timeRangePattern = Regex(
        """(?i)\b(\d{1,2})(?::(\d{2}))?\s*-\s*(\d{1,2})(?::(\d{2}))?\s*(${Meridiem.PATTERN})(?![a-zA-Z0-9])(?:\s+(${TimeZoneInText.ABBREVIATION_PATTERN})(?![a-zA-Z0-9]))?""",
    )

    fun parse(text: String, options: ParseOptions): DateTimeMatch? {
        val match = monthDayPattern.find(text) ?: return null
        val month = parseMonthName(match.groupValues[2]) ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        val weekdayHint = parseWeekdayName(match.groupValues[1])
        val referenceDate = options.referenceInstant.toLocalDateTime(options.timeZone).date
        val year = inferYear(referenceDate, month, day, weekdayHint)
        val date = LocalDate(year, month, day)

        val times = parseTimes(text) ?: return null
        val (startHour, startMinute, endHour, endMinute) = times

        val start = LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, startHour, startMinute)
        val end = LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, endHour, endMinute)
        val timeMatch = timeRangePattern.find(text) ?: ClockTimeInText.findMatch(text)
        val spanStart = match.range.first
        val timeEnd = timeMatch?.range?.last?.plus(1) ?: (match.range.last + 1)
        val dateEnd = match.range.last + 1
        val zoneAbbr = timeMatch?.let { tm ->
            tm.groupValues.getOrNull(6)?.takeIf { it.isNotBlank() }?.uppercase()
                ?: ClockTimeInText.timeZoneAbbreviation(tm)
        }
        val zoneId = zoneAbbr?.let { TimeZoneInText.zoneIdFor(it) }
        val timeStart = timeMatch?.range?.first ?: dateEnd
        val gap = if (timeStart > dateEnd) text.substring(dateEnd, timeStart) else ""
        val proseBetween = gap.replace(Regex("""[\s,;:!.?\-]+"""), "").isNotEmpty()
        val stripFragments = buildList {
            add(match.value)
            timeMatch?.value?.trim()?.let { add(it) }
            zoneAbbr?.let { add(it) }
        }
        return if (proseBetween) {
            DateTimeMatch(
                start = start,
                end = end,
                allDay = false,
                matchedText = match.value,
                rangeStart = spanStart,
                rangeEndExclusive = dateEnd,
                hasCalendarDate = true,
                timeZoneId = zoneId,
                timeZoneAbbreviation = zoneAbbr,
                stripFragments = stripFragments,
            )
        } else {
            val spanEnd = maxOf(dateEnd, timeEnd)
            DateTimeMatch(
                start = start,
                end = end,
                allDay = false,
                matchedText = text.substring(spanStart, spanEnd),
                rangeStart = spanStart,
                rangeEndExclusive = spanEnd,
                hasCalendarDate = true,
                timeZoneId = zoneId,
                timeZoneAbbreviation = zoneAbbr,
                stripFragments = stripFragments,
            )
        }
    }

    private fun inferYear(
        reference: LocalDate,
        month: Int,
        day: Int,
        weekdayHint: DayOfWeek?,
    ): Int {
        for (year in reference.year..reference.year + 1) {
            val date = safeDate(year, month, day) ?: continue
            if (date < reference) continue
            if (weekdayHint != null && date.dayOfWeek != weekdayHint) continue
            return year
        }
        return reference.year + 1
    }

    private fun parseTimes(text: String): Quadruple? {
        timeRangePattern.find(text)?.let { range ->
            val startMinute = range.groupValues[2].toIntOrNull() ?: 0
            val endMinute = range.groupValues[4].toIntOrNull() ?: 0
            val startHour = to24Hour(range.groupValues[1].toInt(), range.groupValues[5])
            val endHour = to24Hour(range.groupValues[3].toInt(), range.groupValues[5])
            return Quadruple(startHour, startMinute, endHour, endMinute)
        }
        val clock = ClockTimeInText.parse(text) ?: return null
        val endHour = (clock.hour + 1).coerceAtMost(23)
        return Quadruple(clock.hour, clock.minute, endHour, clock.minute)
    }

    private fun to24Hour(hour12: Int, amPm: String): Int {
        var hour = hour12
        when (Meridiem.normalize(amPm)) {
            "am" -> if (hour == 12) hour = 0
            "pm" -> if (hour != 12) hour += 12
        }
        return hour
    }

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? =
        runCatching { LocalDate(year, month, day) }.getOrNull()

    private fun parseMonthName(token: String): Int? = when (token.lowercase().removeSuffix(".").take(3)) {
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

    private fun parseWeekdayName(token: String): DayOfWeek? {
        if (token.isBlank()) return null
        return when (token.lowercase()) {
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

    private data class Quadruple(
        val startHour: Int,
        val startMinute: Int,
        val endHour: Int,
        val endMinute: Int,
    )
}