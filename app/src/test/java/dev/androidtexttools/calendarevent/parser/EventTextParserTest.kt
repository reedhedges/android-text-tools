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
    fun htmlAppointmentUsesLeadingClauseAsTitle() {
        val dec7 = ParseOptions(
            referenceInstant = Instant.parse("2026-12-07T15:00:00Z"),
            timeZone = TimeZone.of("America/New_York"),
            locale = Locale.US,
        )
        val plain = """
            Your appointment with Christine at Keene Massage Therapy, Keene Office, on
            Monday, November 23 at 11:00 AM is now scheduled. I look forward to seeing you!
            """.trimIndent()
        val expectedTitle = "Your appointment with Christine at Keene Massage Therapy Keene Office"
        val fromPlain = (EventTextParser(dec7).parse(plain, isHtml = false) as ParseOutcome.Ready).event
        assertEquals(expectedTitle, fromPlain.title)

        val wrappedHtml = """
            <br>
            Your appointment with Christine at Keene Massage Therapy, Keene Office, on
            Monday, November 23 at 11:00 AM is now scheduled. I look forward to seeing
            you!&nbsp;<br>
            You can visit <a href="http://example.com/appt">this link</a> to view or modify your appointment.
            """.trimIndent()
        val fromHtml = (EventTextParser(dec7).parse(wrappedHtml, isHtml = true) as ParseOutcome.Ready).event
        assertEquals(expectedTitle, fromHtml.title)
        assertTrue(fromHtml.title.length <= CalendarTitle.MAX_LENGTH)
    }

    @Test
    fun htmlAnchorRewritesToTextAndUrlInDescription() {
        val dec7 = ParseOptions(
            referenceInstant = Instant.parse("2026-12-07T15:00:00Z"),
            timeZone = TimeZone.of("America/New_York"),
            locale = Locale.US,
        )
        val href = "http://someurlnowanonymized.com/foo&bar=baz?key=12345&something=somethingelse"
        val html = """
            Your appointment on Monday, November 23 at 11:00 AM is now scheduled.
            You can visit <a href="$href">this link</a> to view or modify your appointment.
            """.trimIndent()
        val event = (EventTextParser(dec7).parse(html, isHtml = true) as ParseOutcome.Ready).event
        assertTrue(event.description.contains("this link $href"))
        assertTrue(event.urls.contains(href))
    }

    @Test
    fun memorialParkTitleOmitsTrailingAt() {
        val dec7 = ParseOptions(
            referenceInstant = Instant.parse("2026-12-07T15:00:00Z"),
            timeZone = TimeZone.of("America/New_York"),
            locale = Locale.US,
        )
        val event = (EventTextParser(dec7).parse("Tree Lighting at Memorial Park at 5pm.") as ParseOutcome.Ready).event
        assertEquals("Tree Lighting", event.title)
    }

    @Test
    fun polishKeepsMeaningfulAtInMiddle() {
        val polished = CalendarTitle.polish("Your appointment with Christine at Keene Massage Therapy, Keene Office")
        assertEquals("Your appointment with Christine at Keene Massage Therapy Keene Office", polished)
    }

    @Test
    fun truncatesVeryLongTitles() {
        val long = "A".repeat(100)
        assertTrue(CalendarTitle.truncate(long).length <= CalendarTitle.MAX_LENGTH)
        assertTrue(CalendarTitle.truncate(long).endsWith("…"))
    }

    @Test
    fun failsWhenTwoPerformanceDatesPresent() {
        val text = """
            Performances:
             Thursday, March 18 @ 8 pm
             Saturday, March 20 @ 2 pm

            Reserve Tickets Here: https://ci.ovationtix.com/34754/production/1297479
            """.trimIndent()
        val outcome = parser.parse(text)
        assertTrue(outcome is ParseOutcome.NoCalendarDate)
        assertEquals(EventTextParser.MULTIPLE_DATES_REASON, (outcome as ParseOutcome.NoCalendarDate).reason)
    }

    @Test
    fun parsesDateLabelExample() {
        val outcome = parser.parse("Date: 12/20/2026 11:30 AM - Foo Deadline")
        assertTrue(outcome is ParseOutcome.Ready)
        val event = (outcome as ParseOutcome.Ready).event
        assertEquals("Foo Deadline", event.title)
        assertTrue(event.startEpochMillis != null)
    }

    @Test
    fun assumesTodayForTimeOnlyMemorialParkExample() {
        val dec7 = ParseOptions(
            referenceInstant = Instant.parse("2026-12-07T15:00:00Z"),
            timeZone = TimeZone.of("America/New_York"),
            locale = Locale.US,
        )
        val event = (EventTextParser(dec7).parse("Tree Lighting at Memorial Park at 5pm.") as ParseOutcome.Ready).event
        val zone = java.time.ZoneId.of("America/New_York")
        val start = java.time.Instant.ofEpochMilli(event.startEpochMillis!!).atZone(zone)
        assertEquals(2026, start.year)
        assertEquals(12, start.monthValue)
        assertEquals(7, start.dayOfMonth)
        assertEquals(17, start.hour)
    }

    @Test
    fun onTheNthUsesTodayWhenReferenceIsThatDay() {
        val dec7 = ParseOptions(
            referenceInstant = Instant.parse("2026-12-07T15:00:00Z"),
            timeZone = TimeZone.of("America/New_York"),
            locale = Locale.US,
        )
        val event = (EventTextParser(dec7).parse("Wendy will give you a call on the 7th at 4pm") as ParseOutcome.Ready).event
        val zone = java.time.ZoneId.of("America/New_York")
        val start = java.time.Instant.ofEpochMilli(event.startEpochMillis!!).atZone(zone)
        assertEquals(2026, start.year)
        assertEquals(12, start.monthValue)
        assertEquals(7, start.dayOfMonth)
        assertEquals(16, start.hour)
    }

    @Test
    fun nov29WithoutYearUsesNextYearAfterDecember() {
        val dec7 = ParseOptions(
            referenceInstant = Instant.parse("2026-12-07T15:00:00Z"),
            timeZone = TimeZone.of("America/New_York"),
            locale = Locale.US,
        )
        val text = "Don't miss this event Sunday Nov. 29th 4-6pm at the VCC!"
        val event = (EventTextParser(dec7).parse(text) as ParseOutcome.Ready).event
        val zone = java.time.ZoneId.of("America/New_York")
        val start = java.time.Instant.ofEpochMilli(event.startEpochMillis!!).atZone(zone)
        val end = java.time.Instant.ofEpochMilli(event.endEpochMillis!!).atZone(zone)
        assertEquals(2027, start.year)
        assertEquals(11, start.monthValue)
        assertEquals(29, start.dayOfMonth)
        assertEquals(16, start.hour)
        assertEquals(18, end.hour)
    }

    @Test
    fun onFridayUsesNextFridayAndThreePm() {
        val dec7Monday = ParseOptions(
            referenceInstant = Instant.parse("2026-12-07T15:00:00Z"),
            timeZone = TimeZone.of("America/New_York"),
            locale = Locale.US,
        )
        val text = "quick check in on Friday around 3pm. Call Mary at 123-867-5309."
        val event = (EventTextParser(dec7Monday).parse(text) as ParseOutcome.Ready).event
        val zone = java.time.ZoneId.of("America/New_York")
        val start = java.time.Instant.ofEpochMilli(event.startEpochMillis!!).atZone(zone)
        assertEquals(2026, start.year)
        assertEquals(12, start.monthValue)
        assertEquals(11, start.dayOfMonth)
        assertEquals(15, start.hour)
        assertEquals(0, start.minute)
        assertEquals("quick check in", event.title)
    }

    @Test
    fun polishKeepsTrailingInInVerbPhrases() {
        assertEquals("quick check in", CalendarTitle.polish("quick check in"))
        assertEquals("quick check in", CalendarTitle.polish("quick check in on Friday around 3pm"))
    }

    @Test
    fun onTheNthRollsToNextMonthAfterDayPasses() {
        val dec8 = ParseOptions(
            referenceInstant = Instant.parse("2026-12-08T15:00:00Z"),
            timeZone = TimeZone.of("America/New_York"),
            locale = Locale.US,
        )
        val event = (EventTextParser(dec8).parse("on the 7th at 4pm") as ParseOutcome.Ready).event
        val zone = java.time.ZoneId.of("America/New_York")
        val start = java.time.Instant.ofEpochMilli(event.startEpochMillis!!).atZone(zone)
        assertEquals(2027, start.year)
        assertEquals(1, start.monthValue)
        assertEquals(7, start.dayOfMonth)
    }

    @Test
    fun bergNewWorksPromoUsesMarchRangeAndFirstLineTitle() {
        val dec7 = ParseOptions(
            referenceInstant = Instant.parse("2026-12-07T15:00:00Z"),
            timeZone = TimeZone.of("America/New_York"),
            locale = Locale.US,
        )
        val text = """
            'Berg New Works Tickets
            NOW ON SALE!

            March 18-21, 2027
            Tickets for these performances are very limited!
            """.trimIndent()
        val event = (EventTextParser(dec7).parse(text) as ParseOutcome.Ready).event
        assertEquals("'Berg New Works Tickets", event.title)
        assertTrue(event.title.contains("2027").not())
        assertTrue(event.allDay)
        val zone = java.time.ZoneId.of("America/New_York")
        val start = java.time.Instant.ofEpochMilli(event.startEpochMillis!!).atZone(zone)
        val end = java.time.Instant.ofEpochMilli(event.endEpochMillis!!).atZone(zone)
        assertEquals(2027, start.year)
        assertEquals(3, start.monthValue)
        assertEquals(18, start.dayOfMonth)
        assertEquals(21, end.dayOfMonth)
    }
}