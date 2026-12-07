package dev.androidtexttools.calendarevent.parser.datetime

import dev.androidtexttools.calendarevent.parser.ParseOptions
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

internal object PartialDateResolver {
    private val yearInTextPattern = Regex("""\b(19|20)\d{2}\b""")
    private val monthDayRangePattern = Regex(
        """(?i)\b([A-Za-z]{3,9})\s+(\d{1,2})\s*-\s*(\d{1,2})\b""",
    )
    private val yearImmediatelyAfterRange = Regex("""^\s*,\s*((?:19|20)\d{2})\b""")

    private data class RangeMatchSpan(val matchedText: String, val rangeStart: Int, val rangeEndExclusive: Int)

    private fun spanForMonthDayRange(source: String, match: MatchResult): RangeMatchSpan {
        var endExclusive = match.range.last + 1
        val tail = source.substring(endExclusive)
        yearImmediatelyAfterRange.find(tail)?.let { yearTrail ->
            endExclusive += yearTrail.range.last + 1
        }
        val start = match.range.first
        return RangeMatchSpan(
            matchedText = source.substring(start, endExclusive),
            rangeStart = start,
            rangeEndExclusive = endExclusive,
        )
    }

    fun propagateYearFromSameLine(text: String, match: DateTimeMatch): DateTimeMatch {
        val year = yearInTextPattern.find(text)?.value?.toIntOrNull() ?: return match
        if (match.start.year in 1900..2100) return match
        val start = match.start.withYear(year)
        val end = match.end?.withYear(year)
        return match.copy(start = start, end = end, hasCalendarDate = true)
    }

    fun inferMissingYear(
        text: String,
        match: DateTimeMatch,
        options: ParseOptions,
    ): DateTimeMatch {
        if (match.start.year in 1900..2100) return match
        val referenceDate = options.referenceInstant.toLocalDateTime(options.timeZone).date
        var candidate = match.start.withYear(referenceDate.year)
        if (candidate.date < referenceDate) {
            candidate = candidate.withYear(referenceDate.year + 1)
        }
        val weekday = weekdayInText(text)
        if (weekday != null) {
            candidate = alignToWeekday(referenceDate, candidate, weekday, match.start)
        }
        val end = match.end?.let { end ->
            var endCandidate = end.withYear(candidate.year)
            if (endCandidate.date < candidate.date) {
                endCandidate = endCandidate.withYear(candidate.year + 1)
            }
            endCandidate
        }
        return match.copy(start = candidate, end = end, hasCalendarDate = true)
    }

    fun inferFromOrdinalDay(
        text: String,
        options: ParseOptions,
        time: LocalDateTime?,
    ): LocalDateTime? {
        val day = OrdinalDayOfMonth.dayFromText(text) ?: return time
        val referenceDate = options.referenceInstant.toLocalDateTime(options.timeZone).date
        val date = OrdinalDayOfMonth.nextOnOrAfter(referenceDate, day)
        val base = time ?: LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, 0, 0)
        return LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, base.hour, base.minute, base.second, base.nanosecond)
    }

    fun preferOrdinalDayOverParsed(
        text: String,
        options: ParseOptions,
        parsed: DateTimeMatch?,
    ): DateTimeMatch? {
        val ordinal = ordinalDayOfMonthPattern.find(text) ?: return parsed
        val day = ordinal.groupValues[1].toInt()
        val referenceDate = options.referenceInstant.toLocalDateTime(options.timeZone).date
        val date = OrdinalDayOfMonth.nextOnOrAfter(referenceDate, day)
        val clock = ClockTimeInText.parse(text)
        val time = parsed?.start
        val start = LocalDateTime(
            date.year,
            date.monthNumber,
            date.dayOfMonth,
            clock?.hour ?: time?.hour ?: 0,
            clock?.minute ?: time?.minute ?: 0,
            time?.second ?: 0,
        )
        return DateTimeMatch(
            start = start,
            end = null,
            allDay = false,
            matchedText = ordinal.value,
            rangeStart = ordinal.range.first,
            rangeEndExclusive = ordinal.range.last + 1,
            hasCalendarDate = true,
        )
    }

    fun preferNamedWeekdayOverParsed(
        text: String,
        options: ParseOptions,
        parsed: DateTimeMatch?,
    ): DateTimeMatch? {
        if (!NamedWeekday.appliesTo(text)) return parsed
        val span = NamedWeekday.onWeekdayMatch(text) ?: return parsed
        val weekday = NamedWeekday.weekdayInText(text) ?: return parsed
        val referenceDate = options.referenceInstant.toLocalDateTime(options.timeZone).date
        val date = NamedWeekday.nextOnOrAfter(referenceDate, weekday)
        val clock = ClockTimeInText.parse(text)
        val time = parsed?.start
        val start = LocalDateTime(
            date.year,
            date.monthNumber,
            date.dayOfMonth,
            clock?.hour ?: time?.hour ?: 0,
            clock?.minute ?: time?.minute ?: 0,
            time?.second ?: 0,
        )
        return DateTimeMatch(
            start = start,
            end = null,
            allDay = false,
            matchedText = span.value,
            rangeStart = span.range.first,
            rangeEndExclusive = span.range.last + 1,
            hasCalendarDate = true,
        )
    }

    fun parseMonthDayRangeLine(line: String, options: ParseOptions): DateTimeMatch? {
        val match = monthDayRangePattern.find(line) ?: return null
        val month = parseMonthName(match.groupValues[1]) ?: return null
        val startDay = match.groupValues[2].toIntOrNull() ?: return null
        val endDay = match.groupValues[3].toIntOrNull() ?: return null
        var year = yearInTextPattern.find(line)?.value?.toIntOrNull()
        val referenceDate = options.referenceInstant.toLocalDateTime(options.timeZone).date
        if (year == null) {
            year = referenceDate.year
            val startDate = LocalDate(year, month, startDay)
            if (startDate < referenceDate) year = referenceDate.year + 1
        }
        val start = LocalDateTime(year, month, startDay, 0, 0)
        val end = LocalDateTime(year, month, endDay, 23, 59, 59)
        val span = spanForMonthDayRange(line, match)
        return DateTimeMatch(
            start = start,
            end = end,
            allDay = true,
            matchedText = span.matchedText,
            rangeStart = span.rangeStart,
            rangeEndExclusive = span.rangeEndExclusive,
            hasCalendarDate = true,
        )
    }

    fun parseDecemberRangeWithYear(text: String, options: ParseOptions): DateTimeMatch? {
        val rangePattern = Regex("""(?i)\b([A-Za-z]{3,9})\s+(\d{1,2})\s*-\s*(\d{1,2})\b""")
        val match = rangePattern.find(text) ?: return null
        val span = spanForMonthDayRange(text, match)
        val year = yearInTextPattern.find(span.matchedText)?.value?.toIntOrNull()
            ?: yearInTextPattern.find(text)?.value?.toIntOrNull()
            ?: return null
        val month = parseMonthName(match.groupValues[1]) ?: return null
        val startDay = match.groupValues[2].toIntOrNull() ?: return null
        val endDay = match.groupValues[3].toIntOrNull() ?: return null
        val start = LocalDateTime(year, month, startDay, 0, 0)
        val end = LocalDateTime(year, month, endDay, 23, 59, 59)
        return DateTimeMatch(
            start = start,
            end = end,
            allDay = true,
            matchedText = span.matchedText,
            rangeStart = span.rangeStart,
            rangeEndExclusive = span.rangeEndExclusive,
            hasCalendarDate = true,
        )
    }

    private fun weekdayInText(text: String): DayOfWeek? {
        val days = listOf(
            "monday" to DayOfWeek.MONDAY,
            "tuesday" to DayOfWeek.TUESDAY,
            "wednesday" to DayOfWeek.WEDNESDAY,
            "thursday" to DayOfWeek.THURSDAY,
            "friday" to DayOfWeek.FRIDAY,
            "saturday" to DayOfWeek.SATURDAY,
            "sunday" to DayOfWeek.SUNDAY,
        )
        val lower = text.lowercase()
        return days.firstOrNull { lower.contains(it.first) }?.second
    }

    private fun alignToWeekday(
        referenceDate: LocalDate,
        monthDay: LocalDateTime,
        target: DayOfWeek,
        timeSource: LocalDateTime,
    ): LocalDateTime {
        var date = monthDay.date
        for (offset in 0..370) {
            val candidate = monthDay.date.plus(offset, DateTimeUnit.DAY)
            if (candidate.dayOfWeek == target && candidate >= referenceDate) {
                date = candidate
                break
            }
        }
        return LocalDateTime(
            date.year,
            date.monthNumber,
            date.dayOfMonth,
            timeSource.hour,
            timeSource.minute,
            timeSource.second,
            timeSource.nanosecond,
        )
    }

    private fun LocalDateTime.withYear(year: Int): LocalDateTime =
        LocalDateTime(year, monthNumber, dayOfMonth, hour, minute, second, nanosecond)

    private fun parseMonthName(token: String): Int? = when (token.lowercase().take(3)) {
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
}