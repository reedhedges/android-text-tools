package dev.androidtexttools.calendarevent.parser.datetime

import dev.androidtexttools.calendarevent.parser.ParseOptions
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

internal class MultilingualDateTimeExtractor(
    private val options: ParseOptions,
) {
    private val icuEngine = IcuDateTimeEngine(options)
    private val kwhenEngine = KWhenEngine(options)

    fun extract(text: String, datetimeFocus: String): DateTimeMatch? {
        val focus = pickDatetimeSubstring(text, datetimeFocus)
        val maskedFocus = focus

        PartialDateResolver.parseDecemberRangeWithYear(text, options)?.let { return it }
        PartialDateResolver.parseMonthDayRangeLine(text, options)?.let { return it }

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
        val withOrdinal = PartialDateResolver.preferOrdinalDayOverParsed(text, options, ordinalMerged ?: kwhen)
        return withOrdinal?.let { finalize(it, text) }
    }

    private fun finalize(match: DateTimeMatch, fullText: String): DateTimeMatch {
        var resolved = PartialDateResolver.propagateYearFromSameLine(fullText, match)
        resolved = PartialDateResolver.inferMissingYear(fullText, resolved, options)
        if (!resolved.hasCalendarDate && looksLikeTimeOnly(resolved)) {
            return resolved.copy(hasCalendarDate = false)
        }
        return resolved
    }

    private fun looksLikeTimeOnly(match: DateTimeMatch): Boolean {
        val lower = match.matchedText.lowercase()
        val hasDateWord = Regex("""\b(\d{1,2}/\d{1,2}|jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|monday|tuesday|wednesday|thursday|friday|saturday|sunday|tomorrow|today|\d{1,2}(?:st|nd|rd|th))\b""")
            .containsMatchIn(lower)
        return !hasDateWord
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