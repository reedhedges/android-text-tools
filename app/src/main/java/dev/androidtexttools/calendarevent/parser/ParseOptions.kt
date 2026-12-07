package dev.androidtexttools.calendarevent.parser

import java.util.Locale
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone

data class ParseOptions(
    val referenceInstant: Instant,
    val timeZone: TimeZone = TimeZone.currentSystemDefault(),
    val locale: Locale = Locale.getDefault(),
    /** When true, prefer day/month/year over month/day/year for ambiguous numeric dates. */
    val europeanDateOrder: Boolean = false,
    val prefer24Hour: Boolean? = null,
)