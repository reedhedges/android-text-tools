package dev.androidtexttools.calendarevent.parser.datetime

import ap.panini.kwhen.Parsed
import ap.panini.kwhen.TimeParser
import ap.panini.kwhen.TimeUnit
import ap.panini.kwhen.configs.ENConfig
import dev.androidtexttools.calendarevent.parser.ParseOptions
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

internal class KWhenEngine(
    private val options: ParseOptions,
) {
    private val config: ENConfig = ENConfig(
        use24 = options.prefer24Hour == true,
        timeZone = options.timeZone,
        relativeTo = options.referenceInstant.toEpochMilliseconds(),
    )

    private val parser = TimeParser(config)

    fun findFirst(text: String): DateTimeMatch? =
        parser.parse(text)
            .mapNotNull { it.toMatch() }
            .filter { it.hasCalendarDate }
            .maxByOrNull { it.matchedText.length }
            ?: parser.parse(text).mapNotNull { it.toMatch() }.maxByOrNull { it.rangeEndExclusive - it.rangeStart }

    fun parseAll(text: String): List<DateTimeMatch> =
        parser.parse(text).mapNotNull { it.toMatch() }

    private fun Parsed.toMatch(): DateTimeMatch? {
        val starts = startTime
        if (starts.isEmpty()) return null
        val start = starts.first()
        val hasDate = tagsTimeStart.any { it == TimeUnit.DAY || it == TimeUnit.MONTH || it == TimeUnit.YEAR } ||
            tagsTimeStart.contains(TimeUnit.WEEK) ||
            textContainsDateToken(text)
        val range = range
        val end = endTime
        val allDay = end != null && start.hour == 0 && start.minute == 0 &&
            end.hour == 0 && end.minute == 0 &&
            tagsTimeEnd.isEmpty()
        return DateTimeMatch(
            start = start,
            end = end,
            allDay = allDay,
            matchedText = text,
            rangeStart = range.first,
            rangeEndExclusive = range.last + 1,
            hasCalendarDate = hasDate,
        )
    }

    private fun textContainsDateToken(fragment: String): Boolean {
        val lower = fragment.lowercase()
        return Regex("""\b(today|tomorrow|yesterday|\d{1,2}/\d{1,2}|\d{1,2}(?:st|nd|rd|th)|jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b""")
            .containsMatchIn(lower)
    }
}

internal fun LocalDateTime.toEpochMillis(timeZone: TimeZone): Long =
    toInstant(timeZone).toEpochMilliseconds()