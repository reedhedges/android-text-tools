package dev.androidtexttools.calendarevent.parser.datetime

import dev.androidtexttools.calendarevent.parser.ParseOptions
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

internal class IcuDateTimeEngine(
    private val options: ParseOptions,
) {
    private val formatters: List<DateTimeFormatter> = listOf(
        DateTimeFormatter.ofPattern("M/d/uuuu h:mm a", options.locale),
        DateTimeFormatter.ofPattern("M/d/uuuu H:mm", options.locale),
        DateTimeFormatter.ofPattern("M/d/uuuu", options.locale),
        DateTimeFormatter.ofPattern("MMMM d, uuuu h:mm a", options.locale),
        DateTimeFormatter.ofPattern("EEEE, MMMM d 'at' h:mm a", options.locale),
        DateTimeFormatter.ofPattern("MMMM d, uuuu", options.locale),
    )

    fun findFirst(text: String): DateTimeMatch? {
        val patterns = listOf(
            Regex("""(?i)\b\d{1,2}/\d{1,2}/\d{4}\s+\d{1,2}:\d{2}\s*[AP]M\b"""),
            Regex("""(?i)\b\d{1,2}/\d{1,2}/\d{4}\b"""),
            Regex("""(?i)\b(?:Sunday|Monday|Tuesday|Wednesday|Thursday|Friday|Saturday),\s+[A-Za-z]+\s+\d{1,2}\s+at\s+\d{1,2}:\d{2}\s*[AP]M\b"""),
            Regex("""(?i)\b[A-Za-z]+\s+\d{1,2},\s*\d{4}\b"""),
        )
        for (pattern in patterns) {
            val match = pattern.find(text) ?: continue
            val parsed = parseSegment(match.value) ?: continue
            return DateTimeMatch(
                start = parsed.toKotlinLocalDateTime(),
                end = null,
                allDay = parsed.toLocalTime() == LocalTime.MIDNIGHT,
                matchedText = match.value,
                rangeStart = match.range.first,
                rangeEndExclusive = match.range.last + 1,
                hasCalendarDate = true,
            )
        }
        return null
    }

    private fun parseSegment(segment: String): LocalDateTime? {
        val trimmed = segment.trim()
        for (formatter in formatters) {
            try {
                return LocalDateTime.parse(trimmed, formatter)
            } catch (_: DateTimeParseException) {
                try {
                    val date = LocalDate.parse(trimmed, formatter)
                    return date.atStartOfDay()
                } catch (_: DateTimeParseException) {
                    // continue
                }
            }
        }
        return null
    }

    private fun LocalDateTime.toKotlinLocalDateTime(): kotlinx.datetime.LocalDateTime =
        kotlinx.datetime.LocalDateTime(year, monthValue, dayOfMonth, hour, minute, second)
}