package dev.androidtexttools.calendarevent.parser.datetime

import kotlinx.datetime.LocalDateTime

internal data class DateTimeMatch(
    val start: LocalDateTime,
    val end: LocalDateTime?,
    val allDay: Boolean,
    val matchedText: String,
    val rangeStart: Int,
    val rangeEndExclusive: Int,
    val hasCalendarDate: Boolean,
)