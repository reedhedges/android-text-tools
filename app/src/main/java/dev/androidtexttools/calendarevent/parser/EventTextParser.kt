package dev.androidtexttools.calendarevent.parser

import dev.androidtexttools.calendarevent.parser.datetime.DateTimeMatch
import dev.androidtexttools.calendarevent.parser.datetime.MultilingualDateTimeExtractor
import dev.androidtexttools.calendarevent.parser.datetime.toEpochMillis

class EventTextParser(
    private val options: ParseOptions,
) {
    private val dateTimeExtractor = MultilingualDateTimeExtractor(options)

    fun parse(raw: String, isHtml: Boolean = false): ParseOutcome {
        val normalized = HtmlInputNormalizer.normalize(raw, isHtml)
        val fullText = normalized.plainText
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
                if (!hasDate && datetime != null) {
                    add("Time found without a calendar date (RejectTimeWithoutCalendarDate)")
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