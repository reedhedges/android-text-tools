package dev.androidtexttools.calendarevent.parser

import dev.androidtexttools.calendarevent.CalendarEventDebugLog
import dev.androidtexttools.calendarevent.parser.datetime.ClockTimeInText
import dev.androidtexttools.calendarevent.parser.datetime.DateTimeMatch
import dev.androidtexttools.calendarevent.parser.datetime.MultipleEventDatesDetector
import dev.androidtexttools.calendarevent.parser.datetime.DateTimeExtractor
import dev.androidtexttools.calendarevent.parser.datetime.toEpochMillis
import kotlinx.datetime.TimeZone

class EventTextParser(
    private val options: ParseOptions,
) {
    private val dateTimeExtractor = DateTimeExtractor(options)

    companion object {
        const val MULTIPLE_DATES_REASON: String =
            "Multiple event dates in text; cannot choose a single event (see TODO.md)"
    }

    fun parse(raw: String, isHtml: Boolean = false): ParseOutcome {
        CalendarEventDebugLog.d("parse: begin (isHtml=$isHtml, rawLength=${raw.length})")
        val normalized = HtmlInputNormalizer.normalize(raw, isHtml)
        val fullText = normalized.plainText
        CalendarEventDebugLog.d("parse: normalized plainTextLength=${fullText.length}")
        if (normalized.urls.isNotEmpty()) {
            CalendarEventDebugLog.d("parse: urls from html/normalize=${normalized.urls}")
        }
        if (MultipleEventDatesDetector.isAmbiguous(fullText)) {
            CalendarEventDebugLog.d("parse: multiple event dates detected — refusing single event")
            return buildNoCalendarDateOutcome(
                normalized = normalized,
                fullText = fullText,
                reason = MULTIPLE_DATES_REASON,
            )
        }
        val labels = StructuredLabels.split(fullText)
        CalendarEventDebugLog.d(
            "parse: labels title=${labels.title?.let { quote(it) }} " +
                "explicitTitle=${labels.explicitTitle?.let { quote(it) }} " +
                "location=${labels.location?.let { quote(it) }}",
        )
        val masked = SpanMasker.maskForDatetime(labels.datetimeSegment)

        val datetime = dateTimeExtractor.extract(
            text = fullText,
            datetimeFocus = masked.text,
        )
        logDateTime(datetime)

        val hasDate = datetime?.hasCalendarDate == true
        val bareUrls = UrlIdentifier.findAll(fullText)
        val allUrls = (normalized.urls + bareUrls).distinct()
        if (bareUrls.isNotEmpty()) {
            CalendarEventDebugLog.d("parse: bare urls in text=$bareUrls")
        }

        val location = LocationHeuristics.extract(
            fullText = fullText,
            labeledLocation = labels.location,
            datetimeRemoved = masked.text,
        )
        CalendarEventDebugLog.d("parse: location used=${location?.let { quote(it) } ?: "null"}")

        val title = TitleResolver.resolve(
            fullText = fullText,
            explicitTitle = labels.explicitTitle,
            labelTitle = labels.title,
            titleHint = normalized.titleHint,
            datetimeMatchTexts = datetime?.fragmentsForTitleStrip().orEmpty(),
            location = location,
        )

        val eventZone = resolveEventTimeZone(datetime)
        val (startMillis, endMillis, allDay) = datetime.toIntentTimes(eventZone)
        CalendarEventDebugLog.d(
            "parse: eventZone=${eventZone.id} startMillis=$startMillis endMillis=$endMillis allDay=$allDay",
        )

        val description = datetime?.timeZoneId?.takeIf { hasDate }?.let { zoneId ->
            val withNote = EventTimeZoneNote.appendIfDifferent(
                description = fullText,
                start = datetime.start,
                end = datetime.end,
                eventZoneId = zoneId,
                eventAbbreviation = datetime.timeZoneAbbreviation,
                userZone = options.timeZone,
            )
            if (withNote != fullText) {
                CalendarEventDebugLog.d(
                    "parse: added cross-timezone note " +
                        "(event=${datetime.timeZoneAbbreviation ?: zoneId}, user=${options.timeZone.id})",
                )
            } else {
                CalendarEventDebugLog.d("parse: event timezone matches user zone; no description note")
            }
            withNote
        } ?: fullText

        val event = ParsedEvent(
            title = title,
            description = description,
            location = location,
            urls = allUrls,
            startEpochMillis = startMillis,
            endEpochMillis = endMillis,
            allDay = allDay,
            hasResolvedCalendarDate = hasDate,
            eventTimeZoneId = if (hasDate) eventZone.id else null,
            warnings = buildList {
                if (!hasDate && datetime != null && ClockTimeInText.parse(fullText) == null) {
                    add("Time found without a calendar date and no assumable clock time")
                }
                if (!hasDate && datetime == null) {
                    add("No date or time recognized")
                }
            },
        )

        return if (hasDate && startMillis != null) {
            CalendarEventDebugLog.d("parse: outcome=Ready title=${quote(title)}")
            ParseOutcome.Ready(event)
        } else {
            val reason = event.warnings.firstOrNull() ?: "No calendar date"
            CalendarEventDebugLog.d("parse: outcome=NoCalendarDate reason=$reason title=${quote(title)}")
            ParseOutcome.NoCalendarDate(
                event = event,
                reason = reason,
            )
        }
    }

    private fun logDateTime(datetime: DateTimeMatch?) {
        if (datetime == null) {
            CalendarEventDebugLog.d("parse: datetime=none recognized")
            return
        }
        CalendarEventDebugLog.d(
            "parse: datetime matchedText=${quote(datetime.matchedText)} " +
                "range=[${datetime.rangeStart},${datetime.rangeEndExclusive}) " +
                "start=${datetime.start} end=${datetime.end} allDay=${datetime.allDay} " +
                "hasCalendarDate=${datetime.hasCalendarDate} " +
                "timeZone=${datetime.timeZoneAbbreviation ?: "none"}" +
                datetime.timeZoneId?.let { "($it)" }.orEmpty(),
        )
    }

    private fun quote(value: String): String = "\"$value\""

    private fun resolveEventTimeZone(datetime: DateTimeMatch?): TimeZone {
        val fromText = datetime?.timeZoneId?.let { id ->
            runCatching { TimeZone.of(id) }.getOrNull()
        }
        return fromText ?: options.timeZone
    }

    private fun buildNoCalendarDateOutcome(
        normalized: NormalizedInput,
        fullText: String,
        reason: String,
    ): ParseOutcome.NoCalendarDate {
        val urls = (normalized.urls + UrlIdentifier.findAll(fullText)).distinct()
        val event = ParsedEvent(
            title = TitleResolver.resolve(
                fullText = fullText,
                explicitTitle = null,
                labelTitle = null,
                titleHint = normalized.titleHint,
                datetimeMatchTexts = emptyList(),
                location = null,
            ),
            description = fullText,
            location = null,
            urls = urls,
            startEpochMillis = null,
            endEpochMillis = null,
            allDay = false,
            hasResolvedCalendarDate = false,
            eventTimeZoneId = null,
            warnings = listOf(reason),
        )
        return ParseOutcome.NoCalendarDate(event = event, reason = reason)
    }

    private fun DateTimeMatch?.toIntentTimes(
        eventZone: TimeZone,
    ): Triple<Long?, Long?, Boolean> {
        if (this == null || !hasCalendarDate) return Triple(null, null, false)
        val start = start.toEpochMillis(eventZone)
        val endMillis = when {
            end != null -> end.toEpochMillis(eventZone)
            allDay -> start + 24 * 60 * 60 * 1000L
            else -> start + 60 * 60 * 1000L
        }
        return Triple(start, endMillis, allDay)
    }
}
