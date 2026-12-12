package dev.androidtexttools.calendarevent.parser.datetime

import dev.androidtexttools.calendarevent.CalendarEventDebugLog
import dev.androidtexttools.calendarevent.parser.ParseOptions
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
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
        if (focus != datetimeFocus) {
            CalendarEventDebugLog.d("datetime: focus substring=\"$focus\"")
        }

        PartialDateResolver.parseDecemberRangeWithYear(text, options)?.let {
            return finalize(it, text, source = "month-day-range-with-year")
        }
        PartialDateResolver.parseMonthDayRangeLine(text, options)?.let {
            return finalize(it, text, source = "month-day-range")
        }

        // Prefer a tight calendar date plus separate clock tokens over parsers that
        // join date→time across intervening title/prose.
        mergeTightDateAndClocks(text)?.let {
            return finalize(it, text, source = "date-plus-separate-clocks")
        }

        MonthDayTimeParser.parse(text, options)?.let {
            return finalize(it, text, source = "month-day-time")
        }

        val performanceLine = pickPerformanceLine(text)
        val lineMatch = performanceLine?.let { line ->
            CalendarEventDebugLog.d("datetime: performance line=\"$line\"")
            kwhenEngine.findFirst(line)?.let { applyEndDefaults(it) }
        }
        if (lineMatch != null) {
            return finalize(lineMatch, text, source = "kwhen-performance-line")
        }

        val kwhen = kwhenEngine.findFirst(maskedFocus)?.let { applyEndDefaults(it) }
        if (kwhen != null && kwhen.hasCalendarDate) {
            return finalize(kwhen, text, source = "kwhen")
        }

        val icu = icuEngine.findFirst(maskedFocus)?.let { applyEndDefaults(it) }
        if (icu != null) {
            return finalize(icu, text, source = "icu")
        }

        if (kwhen != null) {
            return finalize(kwhen, text, source = "kwhen-time-only")
        }

        val ordinalMerged = PartialDateResolver.inferFromOrdinalDay(
            text = maskedFocus,
            options = options,
            time = null,
        )?.let { dayOnly ->
            val clocks = ClockTimeInText.findAll(maskedFocus)
            if (clocks.isNotEmpty()) {
                val startClock = clocks[0]
                val endClock = clocks.getOrNull(1)
                val start = LocalDateTime(
                    dayOnly.year,
                    dayOnly.monthNumber,
                    dayOnly.dayOfMonth,
                    startClock.time.hour,
                    startClock.time.minute,
                )
                val end = endClock?.let {
                    LocalDateTime(
                        dayOnly.year,
                        dayOnly.monthNumber,
                        dayOnly.dayOfMonth,
                        it.time.hour,
                        it.time.minute,
                    )
                }
                val ordinal = ordinalDayOfMonthPattern.find(maskedFocus)
                DateTimeMatch(
                    start = start,
                    end = end,
                    allDay = false,
                    matchedText = ordinal?.value ?: maskedFocus,
                    rangeStart = ordinal?.range?.first ?: 0,
                    rangeEndExclusive = ordinal?.range?.last?.plus(1) ?: maskedFocus.length,
                    hasCalendarDate = true,
                    stripFragments = buildList {
                        ordinal?.value?.let { add(it) }
                        clocks.forEach { add(it.matchedText) }
                    },
                )
            } else {
                val ordinal = ordinalDayOfMonthPattern.find(maskedFocus)
                DateTimeMatch(
                    start = dayOnly,
                    end = null,
                    allDay = false,
                    matchedText = ordinal?.value ?: maskedFocus,
                    rangeStart = ordinal?.range?.first ?: 0,
                    rangeEndExclusive = ordinal?.range?.last?.plus(1) ?: maskedFocus.length,
                    hasCalendarDate = true,
                    stripFragments = listOfNotNull(ordinal?.value),
                )
            }
        }
        return (ordinalMerged ?: kwhen)?.let {
            finalize(it, text, source = if (ordinalMerged != null) "ordinal-day" else "kwhen-fallback")
        }
    }

    /**
     * Builds a match from a tight date token plus separate start/end clocks when present.
     * Intervening prose is never included in [DateTimeMatch.matchedText] or strip fragments.
     */
    private fun mergeTightDateAndClocks(text: String): DateTimeMatch? {
        val referenceYear = options.referenceInstant.toLocalDateTime(options.timeZone).date.year
        val dateSpan = CalendarDateInText.find(text, referenceYear) ?: return null
        var date = dateSpan.date
        if (!dateSpan.hasYear) {
            val ref = options.referenceInstant.toLocalDateTime(options.timeZone).date
            if (date < ref) {
                date = LocalDate(date.year + 1, date.monthNumber, date.dayOfMonth)
            }
        }

        val range = ClockTimeInText.findRange(text)
        val clocks = ClockTimeInText.findAll(text)
        if (range == null && clocks.isEmpty()) {
            // Date only — all-day candidate; leave to other engines if they add times.
            return DateTimeMatch(
                start = LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, 0, 0),
                end = LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, 23, 59, 59),
                allDay = true,
                matchedText = dateSpan.matchedText,
                rangeStart = dateSpan.range.first,
                rangeEndExclusive = dateSpan.range.last + 1,
                hasCalendarDate = true,
                stripFragments = listOf(dateSpan.matchedText),
            )
        }

        val (startClock, endClock, rangeMatch) = if (range != null) {
            Triple(range.first, range.second, range.third)
        } else {
            val start = clocks[0]
            val end = clocks.getOrNull(1)
            Triple(start.time, end?.time, null as MatchResult?)
        }

        // If clocks sit next to the date with only punctuation/space between, a contiguous
        // span is fine; if prose sits between, keep fragments separate for title stripping.
        val firstClockStart = rangeMatch?.range?.first
            ?: clocks.first().range.first
        val gap = if (firstClockStart > dateSpan.range.last + 1) {
            text.substring(dateSpan.range.last + 1, firstClockStart)
        } else {
            ""
        }
        val proseBetween = gap.replace(Regex("""[\s,;:!.?\-]+"""), "").isNotEmpty()

        val start = LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, startClock.hour, startClock.minute)
        val end = if (endClock != null) {
            LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, endClock.hour, endClock.minute)
        } else {
            null
        }

        val zoneAbbr = rangeMatch?.groupValues?.getOrNull(6)?.takeIf { it.isNotBlank() }?.uppercase()
            ?: clocks.firstOrNull()?.timeZoneAbbreviation
            ?: clocks.getOrNull(1)?.timeZoneAbbreviation
        val zoneId = zoneAbbr?.let { TimeZoneInText.zoneIdFor(it) }

        val stripFragments = buildList {
            add(dateSpan.matchedText)
            if (rangeMatch != null) {
                add(rangeMatch.value.trim())
            } else {
                clocks.forEach { add(it.matchedText) }
            }
            zoneAbbr?.let { add(it) }
        }

        val matchedText: String
        val rangeStart: Int
        val rangeEndExclusive: Int
        if (proseBetween) {
            matchedText = dateSpan.matchedText
            rangeStart = dateSpan.range.first
            rangeEndExclusive = dateSpan.range.last + 1
            CalendarEventDebugLog.d(
                "datetime: date and clocks separated by prose; " +
                    "date=\"${dateSpan.matchedText}\" clocks=${stripFragments.drop(1)}",
            )
        } else {
            val endExclusive = rangeMatch?.range?.last?.plus(1)
                ?: clocks.last().range.last + 1
            rangeStart = dateSpan.range.first
            rangeEndExclusive = endExclusive.coerceAtMost(text.length)
            matchedText = text.substring(rangeStart, rangeEndExclusive)
        }

        return DateTimeMatch(
            start = start,
            end = end,
            allDay = false,
            matchedText = matchedText,
            rangeStart = rangeStart,
            rangeEndExclusive = rangeEndExclusive,
            hasCalendarDate = true,
            timeZoneId = zoneId,
            timeZoneAbbreviation = zoneAbbr,
            stripFragments = stripFragments,
        )
    }

    private fun finalize(match: DateTimeMatch, fullText: String, source: String): DateTimeMatch {
        CalendarEventDebugLog.d(
            "datetime: source=$source matchedText=\"${match.matchedText}\" " +
                "start=${match.start} end=${match.end} hasCalendarDate=${match.hasCalendarDate} " +
                "stripFragments=${match.stripFragments}",
        )
        var resolved = match
        val afterOrdinal = PartialDateResolver.preferOrdinalDayOverParsed(fullText, options, resolved) ?: resolved
        if (afterOrdinal != resolved) {
            CalendarEventDebugLog.d(
                "datetime: prefer ordinal day → \"${afterOrdinal.matchedText}\" start=${afterOrdinal.start}",
            )
        }
        resolved = afterOrdinal
        val afterWeekday = PartialDateResolver.preferNamedWeekdayOverParsed(fullText, options, resolved) ?: resolved
        if (afterWeekday != resolved) {
            CalendarEventDebugLog.d(
                "datetime: prefer named weekday → \"${afterWeekday.matchedText}\" start=${afterWeekday.start}",
            )
        }
        resolved = afterWeekday
        val beforeYear = resolved
        resolved = PartialDateResolver.propagateYearFromSameLine(fullText, resolved)
        if (resolved.start.year != beforeYear.start.year) {
            CalendarEventDebugLog.d("datetime: propagated year from text → ${resolved.start.year}")
        }
        val beforeInfer = resolved
        resolved = PartialDateResolver.inferMissingYear(fullText, resolved, options)
        if (resolved.start.year != beforeInfer.start.year || resolved.hasCalendarDate != beforeInfer.hasCalendarDate) {
            CalendarEventDebugLog.d(
                "datetime: inferred year/date → start=${resolved.start} hasCalendarDate=${resolved.hasCalendarDate}",
            )
        }
        if (!resolved.hasCalendarDate && looksLikeTimeOnly(fullText)) {
            CalendarEventDebugLog.d("datetime: time-only text; assuming today's date")
            resolved = assumeTodayForTimeOnly(fullText, resolved)
        }
        // Re-apply separate clocks onto the resolved calendar date when prose separates them,
        // so greedy NLP spans never remain as title-strip text.
        resolved = retainSeparateClockFragments(resolved, fullText)
        val withZone = attachTimeZone(resolved, fullText)
        if (withZone.timeZoneId != null && resolved.timeZoneId == null) {
            CalendarEventDebugLog.d(
                "datetime: attached timezone ${withZone.timeZoneAbbreviation} (${withZone.timeZoneId})",
            )
        } else if (withZone.timeZoneId != null) {
            CalendarEventDebugLog.d(
                "datetime: timezone ${withZone.timeZoneAbbreviation} (${withZone.timeZoneId})",
            )
        }
        return withZone
    }

    /**
     * If the match span includes non-datetime prose between a date and clocks, shrink it and
     * record discrete strip fragments instead.
     */
    private fun retainSeparateClockFragments(match: DateTimeMatch, fullText: String): DateTimeMatch {
        if (!match.hasCalendarDate) return match
        if (match.stripFragments.isNotEmpty()) return match
        val referenceYear = options.referenceInstant.toLocalDateTime(options.timeZone).date.year
        val dateSpan = CalendarDateInText.find(fullText, referenceYear) ?: return match
        val clocks = ClockTimeInText.findAll(fullText)
        val range = ClockTimeInText.findRange(fullText)
        if (clocks.isEmpty() && range == null) return match

        val firstClockStart = range?.third?.range?.first ?: clocks.first().range.first
        if (firstClockStart <= dateSpan.range.last + 1) return match
        val gap = fullText.substring(dateSpan.range.last + 1, firstClockStart)
        if (gap.replace(Regex("""[\s,;:!.?\-]+"""), "").isEmpty()) return match

        val startClock = range?.first ?: clocks[0].time
        val endClock = range?.second ?: clocks.getOrNull(1)?.time
        var date = dateSpan.date
        if (!dateSpan.hasYear) {
            val ref = options.referenceInstant.toLocalDateTime(options.timeZone).date
            date = LocalDate(match.start.year, date.monthNumber, date.dayOfMonth)
            if (LocalDate(date.year, date.monthNumber, date.dayOfMonth) < ref && match.start.year >= ref.year) {
                date = LocalDate(match.start.year, date.monthNumber, date.dayOfMonth)
            }
        } else {
            date = dateSpan.date
        }
        // Prefer the already-resolved year when the tight span lacked one.
        if (!dateSpan.hasYear) {
            date = LocalDate(match.start.year, date.monthNumber, date.dayOfMonth)
        }

        val start = LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, startClock.hour, startClock.minute)
        val end = endClock?.let {
            LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, it.hour, it.minute)
        } ?: match.end?.let {
            LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, it.hour, it.minute, it.second)
        }

        val fragments = buildList {
            add(dateSpan.matchedText)
            if (range != null) {
                add(range.third.value.trim())
            } else {
                clocks.forEach { add(it.matchedText) }
            }
        }
        CalendarEventDebugLog.d(
            "datetime: tightened greedy span → date=\"${dateSpan.matchedText}\" fragments=$fragments",
        )
        return match.copy(
            start = start,
            end = end,
            allDay = false,
            matchedText = dateSpan.matchedText,
            rangeStart = dateSpan.range.first,
            rangeEndExclusive = dateSpan.range.last + 1,
            stripFragments = fragments,
        )
    }

    private fun attachTimeZone(match: DateTimeMatch, fullText: String): DateTimeMatch {
        if (match.timeZoneId != null) {
            return extendMatchThroughZone(match, fullText)
        }
        val clock = ClockTimeInText.findMatch(fullText)
        val fromClock = clock?.let { ClockTimeInText.timeZoneAbbreviation(it) }
            ?.let { abbr ->
                TimeZoneInText.zoneIdFor(abbr)?.let { zoneId ->
                    match.copy(
                        timeZoneId = zoneId,
                        timeZoneAbbreviation = abbr,
                    )
                }
            }
        if (fromClock != null) {
            return extendMatchThroughZone(fromClock, fullText)
        }
        val found = TimeZoneInText.findForDateTimeMatch(
            text = fullText,
            rangeStart = match.rangeStart,
            rangeEndExclusive = match.rangeEndExclusive,
        ) ?: return match
        return extendMatchThroughZone(
            match.copy(
                timeZoneId = found.zoneId,
                timeZoneAbbreviation = found.abbreviation,
            ),
            fullText,
            zoneEndExclusive = found.range.last + 1,
        )
    }

    private fun extendMatchThroughZone(
        match: DateTimeMatch,
        fullText: String,
        zoneEndExclusive: Int? = null,
    ): DateTimeMatch {
        // Only extend a contiguous match when clocks are adjacent; never bridge prose.
        if (match.stripFragments.size > 1) {
            val abbr = match.timeZoneAbbreviation ?: return match
            val fragments = match.stripFragments.toMutableList()
            if (fragments.none { it.equals(abbr, ignoreCase = true) }) {
                fragments += abbr
            }
            return match.copy(stripFragments = fragments)
        }
        val end = zoneEndExclusive
            ?: TimeZoneInText.findAfter(fullText, match.rangeEndExclusive)?.range?.last?.plus(1)
            ?: match.rangeEndExclusive
        if (end <= match.rangeEndExclusive) return match
        val start = match.rangeStart.coerceIn(0, fullText.length)
        val safeEnd = end.coerceIn(start, fullText.length)
        val between = fullText.substring(match.rangeEndExclusive, safeEnd)
        // If extending would skip letters (prose), keep zone only as a strip fragment.
        if (between.any { it.isLetter() } && TimeZoneInText.findAfter(fullText, match.rangeEndExclusive) == null) {
            return match
        }
        val zoneOnly = TimeZoneInText.findAfter(fullText, match.rangeEndExclusive)
        if (zoneOnly != null && zoneOnly.range.first > match.rangeEndExclusive) {
            val gap = fullText.substring(match.rangeEndExclusive, zoneOnly.range.first)
            if (gap.any { it.isLetter() }) {
                val abbr = match.timeZoneAbbreviation ?: zoneOnly.abbreviation
                return match.copy(
                    stripFragments = (match.fragmentsForTitleStrip() + abbr).distinct(),
                )
            }
        }
        return match.copy(
            matchedText = fullText.substring(start, safeEnd),
            rangeEndExclusive = safeEnd,
        )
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
        val clockMatch = ClockTimeInText.findMatch(fullText)
        return applyEndDefaults(
            match.copy(
                start = start,
                end = null,
                hasCalendarDate = true,
                allDay = false,
                matchedText = clockMatch?.value?.trim() ?: match.matchedText,
                rangeStart = clockMatch?.range?.first ?: match.rangeStart,
                rangeEndExclusive = clockMatch?.range?.last?.plus(1) ?: match.rangeEndExclusive,
                stripFragments = listOfNotNull(clockMatch?.value?.trim()),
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
