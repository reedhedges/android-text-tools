package dev.androidtexttools.calendarevent.parser.datetime

import dev.androidtexttools.calendarevent.parser.ParseOptions
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

internal class DateTimeExtractor(
    private val options: ParseOptions,
) {
    private val icuEngine = IcuDateTimeEngine(options)
    private val kwhenEngine = KWhenEngine(options)

    fun extract(text: String, datetimeFocus: String): DateTimeMatch? {
        if (MultipleEventDatesDetector.isAmbiguous(text)) return null

        val focus = pickDatetimeSubstring(text, datetimeFocus)
        val maskedFocus = focus

        PartialDateResolver.parseDecemberRangeWithYear(text, options)?.let { return it }
        PartialDateResolver.parseMonthDayRangeLine(text, options)?.let { return it }
        MonthDayTimeParser.parse(text, options)?.let { return finalize(it, text) }

        val performanceLine = pickPerformanceLine(text)
        val lineMatch = performanceLine?.let { line ->
            kwhenEngine.findFirst(line)?.let { applyEndDefaults(it) }
        }
        if (lineMatch != null) {
            return finalize(lineMatch, text)
        }

        val kwhen = kwhenEngine.findFirst(maskedFocus)?.let { applyEndDefaults(it) }
        if (kwhen != null && kwhen.hasCalendarDate) {
            return finalize(kwhen, text)
        }

        val icu = icuEngine.findFirst(maskedFocus)?.let { applyEndDefaults(it) }
        if (icu != null) {
            return finalize(icu, text)
        }

        if (kwhen != null) {
            return finalize(kwhen, text)
        }

        val ordinalMerged = PartialDateResolver.inferFromOrdinalDay(
            text = maskedFocus,
            options = options,
            time = null,
        )?.let { dayOnly ->
            val timeOnly = kwhenEngine.findFirst(maskedFocus)
            if (timeOnly != null && !timeOnly.hasCalendarDate) {
                DateTimeMatch(
                    start = LocalDateTime(
                        dayOnly.year,
                        dayOnly.monthNumber,
                        dayOnly.dayOfMonth,
                        timeOnly.start.hour,
                        timeOnly.start.minute,
                        timeOnly.start.second,
                    ),
                    end = timeOnly.end,
                    allDay = false,
                    matchedText = maskedFocus,
                    rangeStart = 0,
                    rangeEndExclusive = maskedFocus.length,
                    hasCalendarDate = true,
                )
            } else {
                DateTimeMatch(
                    start = dayOnly,
                    end = null,
                    allDay = false,
                    matchedText = maskedFocus,
                    rangeStart = 0,
                    rangeEndExclusive = maskedFocus.length,
                    hasCalendarDate = true,
                )
            }
        }
        return (ordinalMerged ?: kwhen)?.let { finalize(it, text) }
    }

    private fun finalize(match: DateTimeMatch, fullText: String): DateTimeMatch {
        var resolved = PartialDateResolver.preferOrdinalDayOverParsed(fullText, options, match) ?: match
        resolved = PartialDateResolver.preferNamedWeekdayOverParsed(fullText, options, resolved) ?: resolved
        resolved = PartialDateResolver.propagateYearFromSameLine(fullText, resolved)
        resolved = PartialDateResolver.inferMissingYear(fullText, resolved, options)
        if (!resolved.hasCalendarDate && looksLikeTimeOnly(fullText)) {
            resolved = assumeTodayForTimeOnly(fullText, resolved)
        }
        return resolved
    }

    private fun assumeTodayForTimeOnly(fullText: String, match: DateTimeMatch): DateTimeMatch {
        val clock = ClockTimeInText.parse(fullText)
        val ref = options.referenceInstant.toLocalDateTime(options.timeZone)
        val hour = clock?.hour ?: match.start.hour
        val minute = clock?.minute ?: match.start.minute
        if (clock == null && hour == 0 && minute == 0) {
            return match.copy(hasCalendarDate = false)
        }
        val start = LocalDateTime(ref.year, ref.monthNumber, ref.dayOfMonth, hour, minute)
        return applyEndDefaults(
            match.copy(
                start = start,
                end = null,
                hasCalendarDate = true,
                allDay = false,
            ),
        )
    }

    private fun looksLikeTimeOnly(text: String): Boolean {
        val lower = text.lowercase()
        val hasDateWord = Regex(
            """\b(\d{1,2}/\d{1,2}|jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|monday|tuesday|wednesday|thursday|friday|saturday|sunday|tomorrow|today|tonight|\d{1,2}(?:st|nd|rd|th))\b""",
        ).containsMatchIn(lower)
        return !hasDateWord && ClockTimeInText.parse(text) != null
    }

    private fun applyEndDefaults(match: DateTimeMatch): DateTimeMatch {
        if (match.end != null) return match
        val end = if (match.allDay) {
            addDays(match.start, 1)
        } else {
            addHours(match.start, 1)
        }
        return match.copy(end = end)
    }

    private fun addHours(start: LocalDateTime, hours: Int): LocalDateTime {
        val instant = start.toInstant(options.timeZone)
        return instant.plus(hours * 60L, kotlinx.datetime.DateTimeUnit.MINUTE, options.timeZone)
            .toLocalDateTime(options.timeZone)
    }

    private fun addDays(start: LocalDateTime, days: Int): LocalDateTime {
        val date = start.date.plus(days, kotlinx.datetime.DateTimeUnit.DAY)
        return LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, start.hour, start.minute, start.second)
    }

    private fun pickDatetimeSubstring(fullText: String, datetimeFocus: String): String {
        val promoLine = fullText.lineSequence()
            .map { it.trim() }
            .firstOrNull { Regex("""(?i)[A-Za-z]{3,9}\s+\d{1,2}\s*-\s*\d{1,2}(?:,\s*\d{4})?""").containsMatchIn(it) }
        if (promoLine != null) return promoLine
        if (datetimeFocus.isNotBlank()) return datetimeFocus
        return fullText
    }

    private fun pickPerformanceLine(text: String): String? {
        val yearHint = Regex("""\b(19|20)\d{2}\b""").find(text)?.value
        return text.lineSequence()
            .map { it.trim() }
            .firstOrNull { Regex("""(?i)(monday|tuesday|wednesday|thursday|friday|saturday|sunday).+@\s*\d""").containsMatchIn(it) }
            ?.let { line -> if (yearHint != null && !line.contains(yearHint)) "$line, $yearHint" else line }
            ?: text.lineSequence()
                .map { it.trim() }
                .firstOrNull { Regex("""(?i)@\s*\d{1,2}\s*(?:am|pm)""").containsMatchIn(it) }
                ?.let { line -> if (yearHint != null && !line.contains(yearHint)) "$line, $yearHint" else line }
    }
}