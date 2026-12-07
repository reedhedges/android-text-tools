package dev.androidtexttools.calendarevent.parser

import dev.androidtexttools.calendarevent.parser.datetime.ClockTimeInText
import dev.androidtexttools.calendarevent.parser.datetime.DateTimeMatch
import dev.androidtexttools.calendarevent.parser.datetime.MultipleEventDatesDetector
import dev.androidtexttools.calendarevent.parser.datetime.DateTimeExtractor
import dev.androidtexttools.calendarevent.parser.datetime.toEpochMillis

class EventTextParser(
    private val options: ParseOptions,
) {
    private val dateTimeExtractor = DateTimeExtractor(options)

    companion object {
        const val MULTIPLE_DATES_REASON: String =
            "Multiple event dates in text; cannot choose a single event (see TODO.md)"
    }

    fun parse(raw: String, isHtml: Boolean = false): ParseOutcome {
        val normalized = HtmlInputNormalizer.normalize(raw, isHtml)
        val fullText = normalized.plainText
        if (MultipleEventDatesDetector.isAmbiguous(fullText)) {
            return buildNoCalendarDateOutcome(
                normalized = normalized,
                fullText = fullText,
                reason = MULTIPLE_DATES_REASON,
            )
        }
        val labels = StructuredLabels.split(fullText)
        val masked = SpanMasker.maskForDatetime(labels.datetimeSegment)

        val datetime = dateTimeExtractor.extract(
            text = fullText,
            datetimeFocus = masked.text,
        )

        val hasDate = datetime?.hasCalendarDate == true
        val bareUrls = UrlIdentifier.findAll(fullText)
        val allUrls = (normalized.urls + bareUrls).distinct()

        val location = LocationHeuristics.extract(
            fullText = fullText,
            labeledLocation = labels.location,
            datetimeRemoved = masked.text,
        )

        val title = TitleResolver.resolve(
            fullText = fullText,
            explicitTitle = labels.explicitTitle,
            labelTitle = labels.title,
            titleHint = normalized.titleHint,
            datetimeMatchText = datetime?.matchedText,
            location = location,
        )

        val (startMillis, endMillis, allDay) = datetime.toIntentTimes(options)

        val event = ParsedEvent(
            title = title,
            description = fullText,
            location = location,
            urls = allUrls,
            startEpochMillis = startMillis,
            endEpochMillis = endMillis,
            allDay = allDay,
            hasResolvedCalendarDate = hasDate,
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
            ParseOutcome.Ready(event)
        } else {
            ParseOutcome.NoCalendarDate(
                event = event,
                reason = event.warnings.firstOrNull() ?: "No calendar date",
            )
        }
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
                datetimeMatchText = null,
                location = null,
            ),
            description = fullText,
            location = null,
            urls = urls,
            startEpochMillis = null,
            endEpochMillis = null,
            allDay = false,
            hasResolvedCalendarDate = false,
            warnings = listOf(reason),
        )
        return ParseOutcome.NoCalendarDate(event = event, reason = reason)
    }

    private fun DateTimeMatch?.toIntentTimes(
        options: ParseOptions,
    ): Triple<Long?, Long?, Boolean> {
        if (this == null || !hasCalendarDate) return Triple(null, null, false)
        val zone = options.timeZone
        val start = start.toEpochMillis(zone)
        val endMillis = when {
            end != null -> end.toEpochMillis(zone)
            allDay -> start + 24 * 60 * 60 * 1000L
            else -> start + 60 * 60 * 1000L
        }
        return Triple(start, endMillis, allDay)
    }
}