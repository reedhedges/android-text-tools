package dev.androidtexttools.calendarevent.parser

data class ParsedEvent(
    val title: String,
    val description: String,
    val location: String?,
    val urls: List<String>,
    val startEpochMillis: Long?,
    val endEpochMillis: Long?,
    val allDay: Boolean,
    val hasResolvedCalendarDate: Boolean,
    val warnings: List<String> = emptyList(),
)

sealed class ParseOutcome {
    data class Ready(val event: ParsedEvent) : ParseOutcome()

    data class NoCalendarDate(val event: ParsedEvent, val reason: String) : ParseOutcome()
}