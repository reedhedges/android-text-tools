package dev.androidtexttools.calendarevent.calendar

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import dev.androidtexttools.calendarevent.parser.CalendarEventIntentMapper
import dev.androidtexttools.calendarevent.parser.ParseOutcome
import dev.androidtexttools.calendarevent.parser.ParsedEvent

object CalendarEventIntentFactory {
    fun createInsertIntent(event: ParsedEvent): Intent? {
        if (!event.hasResolvedCalendarDate || event.startEpochMillis == null) return null
        val mapped = CalendarEventIntentMapper.fromParsed(event, ParseOutcome.Ready(event))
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
            return LaunchResult.NoCalendarApp
        }
        return try {
            context.startActivity(intent)
            LaunchResult.Started
        } catch (_: ActivityNotFoundException) {
            LaunchResult.NoCalendarApp
        }
    }

    sealed interface LaunchResult {
        data object Started : LaunchResult

        data object NoResolvableDate : LaunchResult

        data object NoCalendarApp : LaunchResult
    }
}