package dev.androidtexttools.calendarevent.parser

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/**
 * Builds a description note when the event's time zone differs from the user's.
 */
internal object EventTimeZoneNote {
    private val clockFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val zoneFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("z", Locale.US)

    fun appendIfDifferent(
        description: String,
        start: LocalDateTime,
        end: LocalDateTime?,
        eventZoneId: String,
        eventAbbreviation: String?,
        userZone: TimeZone,
    ): String {
        if (eventZoneId == userZone.id) return description
        val eventZone = runCatching { ZoneId.of(eventZoneId) }.getOrNull() ?: return description
        val userZoneId = runCatching { ZoneId.of(userZone.id) }.getOrNull() ?: return description
        val startInstant = Instant.ofEpochMilli(
            start.toInstant(TimeZone.of(eventZoneId)).toEpochMilliseconds(),
        )
        val originalLabel = formatInZone(startInstant, eventZone, eventAbbreviation)
        val convertedLabel = formatInZone(startInstant, userZoneId, abbreviationHint = null)
        val endNote = end?.let { endLocal ->
            val endInstant = Instant.ofEpochMilli(
                endLocal.toInstant(TimeZone.of(eventZoneId)).toEpochMilliseconds(),
            )
            val originalEnd = formatInZone(endInstant, eventZone, eventAbbreviation)
            val convertedEnd = formatInZone(endInstant, userZoneId, abbreviationHint = null)
            " End: $originalEnd → $convertedEnd."
        }.orEmpty()
        val abbr = eventAbbreviation ?: eventZoneId
        val note =
            "Note: This time is in $abbr ($eventZoneId), which differs from your time zone (${userZone.id}). " +
                "Original: $originalLabel; in your time zone: $convertedLabel.$endNote"
        return if (description.isBlank()) note else "$description\n\n$note"
    }

    private fun formatInZone(
        instant: Instant,
        zone: ZoneId,
        abbreviationHint: String?,
    ): String {
        val zoned = instant.atZone(zone)
        val clock = clockFormatter.format(zoned)
        val abbrev = abbreviationHint ?: zoneFormatter.format(zoned)
        return "$clock $abbrev"
    }
}
