package dev.androidtexttools.calendarevent

import dev.androidtexttools.calendarevent.parser.ParsedEvent

internal object TestFixtures {
    fun sampleTimedEvent(
        startEpochMillis: Long = 1_732_689_600_000L,
        endEpochMillis: Long = startEpochMillis + 3_600_000L,
    ): ParsedEvent =
        ParsedEvent(
            title = "Team sync",
            description = "Team sync on Monday at 3pm in room 401",
            location = "Room 401",
            urls = listOf("https://example.com/agenda"),
            startEpochMillis = startEpochMillis,
            endEpochMillis = endEpochMillis,
            allDay = false,
            hasResolvedCalendarDate = true,
        )
}