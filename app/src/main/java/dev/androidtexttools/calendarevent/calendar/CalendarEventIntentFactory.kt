package dev.androidtexttools.calendarevent.calendar

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import dev.androidtexttools.calendarevent.CalendarEventDebugLog
import dev.androidtexttools.calendarevent.parser.CalendarEventIntentMapper
import dev.androidtexttools.calendarevent.parser.ParseOutcome
import dev.androidtexttools.calendarevent.parser.ParsedEvent
import java.time.ZoneId

object CalendarEventIntentFactory {
    fun createInsertIntent(event: ParsedEvent): Intent? {
        if (!event.hasResolvedCalendarDate || event.startEpochMillis == null) {
            CalendarEventDebugLog.d("calendar insert skipped: no resolvable calendar date")
            return null
        }
        val mapped = CalendarEventIntentMapper.fromParsed(event, ParseOutcome.Ready(event))
        logParsedEventForInsert(event, mapped)
        return Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            mapped.extras.forEach { (key, value) ->
                when (value) {
                    null -> Unit
                    is String -> putExtra(key, value)
                    is Long -> putExtra(key, value)
                    is Boolean -> putExtra(key, value)
                    else -> putExtra(key, value.toString())
                }
            }
        }
    }

    fun launchNewEvent(context: Context, event: ParsedEvent): LaunchResult {
        val intent = createInsertIntent(event)
            ?: return LaunchResult.NoResolvableDate
        if (intent.resolveActivity(context.packageManager) == null) {
            CalendarEventDebugLog.d("calendar insert: no calendar app resolves ACTION_INSERT")
            return LaunchResult.NoCalendarApp
        }
        return try {
            context.startActivity(intent)
            CalendarEventDebugLog.d("calendar insert: started calendar composer")
            LaunchResult.Started
        } catch (_: ActivityNotFoundException) {
            CalendarEventDebugLog.d("calendar insert: ActivityNotFoundException")
            LaunchResult.NoCalendarApp
        }
    }

    private fun logParsedEventForInsert(
        event: ParsedEvent,
        mapped: CalendarEventIntentMapper.InsertExtras,
    ) {
        val zoneId = event.eventTimeZoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: ZoneId.systemDefault()
        CalendarEventDebugLog.d("========== calendar event (pre-insert) ==========")
        CalendarEventDebugLog.d("  title=${event.title}")
        CalendarEventDebugLog.d("  description=${event.description}")
        CalendarEventDebugLog.d("  location=${event.location}")
        CalendarEventDebugLog.d("  allDay=${event.allDay}")
        CalendarEventDebugLog.d("  eventTimeZoneId=${event.eventTimeZoneId}")
        CalendarEventDebugLog.d("  startEpochMillis=${event.startEpochMillis}")
        CalendarEventDebugLog.d("  endEpochMillis=${event.endEpochMillis}")
        CalendarEventDebugLog.d("  urls=${event.urls}")
        CalendarEventDebugLog.d("  warnings=${event.warnings}")
        CalendarEventDebugLog.d("  Intent extras:")
        mapped.formatForDisplay(zoneId).lineSequence().forEach { line ->
            CalendarEventDebugLog.d("    $line")
        }
        CalendarEventDebugLog.d("========== end calendar event (pre-insert) ==========")
    }

    sealed interface LaunchResult {
        data object Started : LaunchResult

        data object NoResolvableDate : LaunchResult

        data object NoCalendarApp : LaunchResult
    }
}