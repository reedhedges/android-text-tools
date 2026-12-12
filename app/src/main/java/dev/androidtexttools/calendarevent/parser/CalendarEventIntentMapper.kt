package dev.androidtexttools.calendarevent.parser

import android.content.Intent
import android.provider.CalendarContract
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Maps [ParsedEvent] to the extras used by `Intent.ACTION_INSERT` with [CalendarContract.Events.CONTENT_URI].
 * Does not create an [Intent] so the same mapping can be inspected on the JVM in tests.
 */
object CalendarEventIntentMapper {
    /** Stable calendar events URI string for INSERT intents (also safe on JVM unit tests). */
    const val EVENTS_CONTENT_URI: String = "content://com.android.calendar/events"

    data class InsertExtras(
        val action: String = Intent.ACTION_INSERT,
        val dataUri: String = EVENTS_CONTENT_URI,
        val extras: Map<String, Any?>,
    ) {
        fun formatForDisplay(zoneId: ZoneId = ZoneId.systemDefault()): String {
            val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")
            val lines = mutableListOf<String>()
            lines += "action = $action"
            lines += "data = $dataUri"
            extras.forEach { (key, value) ->
                when (key) {
                    CalendarContract.EXTRA_EVENT_BEGIN_TIME,
                    CalendarContract.EXTRA_EVENT_END_TIME,
                    -> {
                        val millis = (value as? Long) ?: return@forEach
                        val formatted = Instant.ofEpochMilli(millis).atZone(zoneId).format(formatter)
                        lines += "$key = $millis  // $formatted"
                    }
                    else -> lines += "$key = ${value?.let { quote(it) } ?: "null"}"
                }
            }
            return lines.joinToString("\n")
        }

        private fun quote(value: Any): String =
            if (value is String) "\"$value\"" else value.toString()
    }

    fun fromParsed(event: ParsedEvent, outcome: ParseOutcome): InsertExtras {
        val extras = linkedMapOf<String, Any?>(
            CalendarContract.Events.TITLE to event.title,
            CalendarContract.Events.DESCRIPTION to event.description,
            CalendarContract.Events.EVENT_LOCATION to event.location,
        )
        if (event.hasResolvedCalendarDate && event.startEpochMillis != null) {
            extras[CalendarContract.EXTRA_EVENT_BEGIN_TIME] = event.startEpochMillis
            extras[CalendarContract.EXTRA_EVENT_END_TIME] = event.endEpochMillis
            extras[CalendarContract.EXTRA_EVENT_ALL_DAY] = event.allDay
            event.eventTimeZoneId?.let { zoneId ->
                extras[CalendarContract.Events.EVENT_TIMEZONE] = zoneId
            }
        }
        if (outcome is ParseOutcome.NoCalendarDate) {
            extras["(parser)"] = outcome.reason
        }
        return InsertExtras(extras = extras)
    }
}