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
    /** IANA id when a zone abbreviation was found with the time (e.g. America/Chicago). */
    val timeZoneId: String? = null,
    /** Abbreviation as written, upper case (e.g. CDT). */
    val timeZoneAbbreviation: String? = null,
    /**
     * Discrete date/time tokens to strip from titles.
     * Prefer these over [matchedText] when date and clocks are separated by prose.
     */
    val stripFragments: List<String> = emptyList(),
) {
    fun fragmentsForTitleStrip(): List<String> =
        stripFragments.ifEmpty { listOf(matchedText).filter { it.isNotBlank() } }
}