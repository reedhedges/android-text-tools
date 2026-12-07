package dev.androidtexttools.calendarevent.parser

import java.util.Locale
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EventTextParserTest {
    private val options = ParseOptions(
        referenceInstant = Instant.parse("2026-11-22T15:00:00Z"),
        timeZone = TimeZone.of("America/New_York"),
        locale = Locale.US,
    )
    private val parser = EventTextParser(options)

    @Test
    fun parsesDateLabelExample() {
        val outcome = parser.parse("Date: 12/20/2026 11:30 AM - Foo Deadline")
        assertTrue(outcome is ParseOutcome.Ready)
        val event = (outcome as ParseOutcome.Ready).event
        assertEquals("Foo Deadline", event.title)
        assertTrue(event.startEpochMillis != null)
    }

    @Test
    fun rejectsTimeOnlyMemorialParkExample() {
        val outcome = parser.parse("Tree Lighting at Memorial Park at 5pm.")
        assertTrue(outcome is ParseOutcome.NoCalendarDate)
    }
}