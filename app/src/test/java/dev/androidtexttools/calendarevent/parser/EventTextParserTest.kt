package dev.androidtexttools.calendarevent.parser

import java.util.Locale
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun titleDropsIsThisWithWeekday() {
        val event = parseReady("Party is this Friday at 7pm")
        assertEquals("Party", event.title)
        val start = startInNewYork(event)
        assertEquals(11, start.dayOfMonth)
        assertEquals(19, start.hour)
    }

    @Test
    fun titleDropsWillBeOnAndIsOnWithDate() {
        assertEquals(
            "Launch party",
            parseReady("Launch party will be on March 10 at 4pm").title,
        )
        assertEquals(
            "Team sync",
            parseReady("Team sync is on Tuesday at 9am").title,
        )
    }

    @Test
    fun titleDropsIsTheWithOrdinalDay() {
        val event = parseReady("Some Event is the 14th at 10:30")
        assertEquals("Some Event", event.title)
        val start = startInNewYork(event)
        assertEquals(14, start.dayOfMonth)
        assertEquals(10, start.hour)
        assertEquals(30, start.minute)
    }

    @Test
    fun isInTheLocationExtractedAndDroppedFromTitle() {
        val event = parseReady("Town hall is in the Community Center on Friday at 6pm")
        assertEquals("Community Center", event.location)
        assertEquals("Town hall", event.title)
        assertTrue(event.title.contains("is in the", ignoreCase = true).not())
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

    private val dec7Options = ParseOptions(
        referenceInstant = Instant.parse("2026-12-07T15:00:00Z"),
        timeZone = TimeZone.of("America/New_York"),
        locale = Locale.US,
    )

    private fun parseReady(text: String): ParsedEvent =
        (EventTextParser(dec7Options).parse(text) as ParseOutcome.Ready).event

    private fun startInNewYork(event: ParsedEvent) =
        java.time.Instant.ofEpochMilli(event.startEpochMillis!!)
            .atZone(java.time.ZoneId.of("America/New_York"))

    private fun endInNewYork(event: ParsedEvent) =
        java.time.Instant.ofEpochMilli(event.endEpochMillis!!)
            .atZone(java.time.ZoneId.of("America/New_York"))

    @Test
    fun coffeeWithJonUsesNextWednesdayAndBluebirdCafe() {
        val event = parseReady("Coffee with Jon on Wednesday at 8:15am, Bluebird Cafe.")
        val start = startInNewYork(event)
        assertEquals(2026, start.year)
        assertEquals(12, start.monthValue)
        assertEquals(9, start.dayOfMonth) // Wed after Mon Dec 7
        assertEquals(8, start.hour)
        assertEquals(15, start.minute)
        assertTrue(event.title.contains("Coffee with Jon", ignoreCase = true))
        assertEquals("Bluebird Cafe", event.location)
        assertTrue(event.title.contains("Bluebird Cafe").not())
    }

    @Test
    fun recitalIsMay3AtTwoPmNextYear() {
        val event = parseReady("The recital is May 3 at 2pm in the school auditorium.")
        val start = startInNewYork(event)
        assertEquals(2027, start.year)
        assertEquals(5, start.monthValue)
        assertEquals(3, start.dayOfMonth)
        assertEquals(14, start.hour)
        assertTrue(event.title.contains("recital", ignoreCase = true))
    }

    @Test
    fun haircutUsesMarch10At445Pm() {
        val event = parseReady(
            "You're confirmed for a haircut on Tuesday, March 10 at 4:45 PM with Alex.",
        )
        val start = startInNewYork(event)
        assertEquals(2027, start.year)
        assertEquals(3, start.monthValue)
        assertEquals(10, start.dayOfMonth)
        assertEquals(16, start.hour)
        assertEquals(45, start.minute)
        assertTrue(event.title.contains("haircut", ignoreCase = true))
    }

    @Test
    fun neighborhoodMeetingUsesApril7TimeRange() {
        val event = parseReady("Neighborhood meeting, April 7, 6:30–8:00pm, town library.")
        val start = startInNewYork(event)
        val end = endInNewYork(event)
        assertEquals(2027, start.year)
        assertEquals(4, start.monthValue)
        assertEquals(7, start.dayOfMonth)
        assertEquals(18, start.hour)
        assertEquals(30, start.minute)
        assertEquals(20, end.hour)
        assertEquals(0, end.minute)
        assertTrue(event.title.contains("Neighborhood meeting", ignoreCase = true))
    }

    @Test
    fun momsAppointmentUsesFourteenthAt1030() {
        val event = parseReady(
            "Mom's appointment is the 14th at 10:30, with Dr. Shah.  Office is on Elm Street.",
        )
        val start = startInNewYork(event)
        assertEquals(2026, start.year)
        assertEquals(12, start.monthValue)
        assertEquals(14, start.dayOfMonth)
        assertEquals(10, start.hour)
        assertEquals(30, start.minute)
        assertTrue(event.title.contains("appointment", ignoreCase = true))
        assertTrue(event.title.contains("is the", ignoreCase = true).not())
        assertEquals("Office is on Elm Street", event.location)
    }

    @Test
    fun onStreetPatternsResolveAsLocation() {
        assertEquals(
            "on Elm Street",
            LocationHeuristics.extract(
                fullText = "Meet me on Elm Street after lunch.",
                labeledLocation = null,
                datetimeRemoved = "Meet me on Elm Street after lunch.",
            ),
        )
        assertEquals(
            "on Elm St.",
            LocationHeuristics.extract(
                fullText = "Pickup on Elm St. at noon.",
                labeledLocation = null,
                datetimeRemoved = "Pickup on Elm St. at noon.",
            ),
        )
        assertEquals(
            "Office is on Elm Street",
            LocationHeuristics.extract(
                fullText = "Office is on Elm Street",
                labeledLocation = null,
                datetimeRemoved = "Office is on Elm Street",
            ),
        )
    }

    @Test
    fun flightArrivesNextSundayAt940Pm() {
        val event = parseReady("Flight arrives Sunday at 9:40pm, Terminal C.")
        val start = startInNewYork(event)
        assertEquals(2026, start.year)
        assertEquals(12, start.monthValue)
        assertEquals(13, start.dayOfMonth) // Sun after Mon Dec 7
        assertEquals(21, start.hour)
        assertEquals(40, start.minute)
        assertTrue(event.title.contains("Flight", ignoreCase = true))
    }

    @Test
    fun gameNightUsesNextFridayAt7pm() {
        val event = parseReady("Game night Friday at 7pm at our place.")
        val start = startInNewYork(event)
        assertEquals(2026, start.year)
        assertEquals(12, start.monthValue)
        assertEquals(11, start.dayOfMonth)
        assertEquals(19, start.hour)
        assertEquals(0, start.minute)
        assertTrue(event.title.contains("Game", ignoreCase = true))
    }

    @Test
    fun keynoteUsesDecember2At9am() {
        // From Dec 7 2026, Dec 2 has passed → next year.
        val event = parseReady("Keynote starts December 2 at 9:00 AM, Grand Hall.")
        val start = startInNewYork(event)
        assertEquals(2027, start.year)
        assertEquals(12, start.monthValue)
        assertEquals(2, start.dayOfMonth)
        assertEquals(9, start.hour)
        assertEquals(0, start.minute)
        assertTrue(event.title.contains("Keynote", ignoreCase = true))
    }

    @Test
    fun hyphenatedDecemberStillParsesKeynote() {
        val event = parseReady("Keynote starts Dec- ember 2 at 9:00 AM, Grand Hall.")
        val start = startInNewYork(event)
        assertEquals(2027, start.year)
        assertEquals(12, start.monthValue)
        assertEquals(2, start.dayOfMonth)
        assertEquals(9, start.hour)
        assertTrue(event.title.contains("Keynote", ignoreCase = true))
    }

    @Test
    fun spacedWednesdayStillParsesCoffee() {
        val event = parseReady("Coffee with Jon on Wednes   day at 8:15am, Bluebird Cafe.")
        val start = startInNewYork(event)
        assertEquals(2026, start.year)
        assertEquals(12, start.monthValue)
        assertEquals(9, start.dayOfMonth) // Wed after Mon Dec 7
        assertEquals(8, start.hour)
        assertEquals(15, start.minute)
        assertTrue(event.title.contains("Coffee", ignoreCase = true))
    }

    @Test
    fun hyphenatedTuesdayStillParsesHaircut() {
        val event = parseReady(
            "You're confirmed for a haircut on Tues-day, March 10 at 4:45 PM with Alex.",
        )
        val start = startInNewYork(event)
        assertEquals(2027, start.year)
        assertEquals(3, start.monthValue)
        assertEquals(10, start.dayOfMonth)
        assertEquals(16, start.hour)
        assertEquals(45, start.minute)
    }

    @Test
    fun spacedAugustStillParsesPicnic() {
        val event = parseReady("Don't miss the picnic on Aug ust 15 at 1pm in the park.")
        val start = startInNewYork(event)
        assertEquals(2027, start.year)
        assertEquals(8, start.monthValue)
        assertEquals(15, start.dayOfMonth)
        assertEquals(13, start.hour)
        assertTrue(event.title.contains("picnic", ignoreCase = true))
    }

    @Test
    fun enDashSeptemberStillParsesConference() {
        val event = parseReady("Conference opens Sep–tember 8 at 10:00 AM, Hall B.")
        val start = startInNewYork(event)
        assertEquals(2027, start.year)
        assertEquals(9, start.monthValue)
        assertEquals(8, start.dayOfMonth)
        assertEquals(10, start.hour)
        assertTrue(event.title.contains("Conference", ignoreCase = true))
    }

    @Test
    fun unusualPunctuationStrippedBeforeParsingFridayMeeting() {
        val event = parseReady("*** Meeting *** on Friday at 3pm in room <37>! ~~confirm~~")
        val start = startInNewYork(event)
        assertEquals(2026, start.year)
        assertEquals(12, start.monthValue)
        assertEquals(11, start.dayOfMonth) // Fri after Mon Dec 7
        assertEquals(15, start.hour)
        assertTrue(event.title.contains("Meeting", ignoreCase = true))
        assertFalse(event.title.contains("*"))
        assertFalse(event.title.contains("<"))
        assertFalse(event.title.contains("~"))
    }

    @Test
    fun serviceWithDottedPmUsesTitleServiceOnly() {
        val event = parseReady("Service - Thursday, December 24 at 5 p.m.")
        val start = startInNewYork(event)
        assertEquals(2026, start.year)
        assertEquals(12, start.monthValue)
        assertEquals(24, start.dayOfMonth)
        assertEquals(17, start.hour)
        assertEquals(0, start.minute)
        assertEquals("Service", event.title)
        assertFalse(event.title.contains("p.m", ignoreCase = true))
        assertFalse(event.title.contains("December", ignoreCase = true))
        assertFalse(event.title.contains("Thursday", ignoreCase = true))
        assertFalse(event.title.contains("5"))
    }

    @Test
    fun serviceWithPmMissingFinalPeriodStillDropsMeridiemFromTitle() {
        val event = parseReady("Service - Thursday, December 24 at 5 p.m")
        assertEquals("Service", event.title)
        assertFalse(event.title.contains("p.m", ignoreCase = true))
        val start = startInNewYork(event)
        assertEquals(17, start.hour)
        assertEquals(24, start.dayOfMonth)
    }

    @Test
    fun polishRemovesDottedMeridiemWithTime() {
        assertEquals(
            "Service",
            CalendarTitle.polish("Service - Thursday, December 24 at 5 p.m."),
        )
        assertEquals(
            "Service",
            CalendarTitle.polish("Service - Thursday, December 24 at 5 p.m"),
        )
        assertEquals(
            "Meeting",
            CalendarTitle.polish("Meeting at 9 a.m."),
        )
        assertEquals(
            "Meeting",
            CalendarTitle.polish("Meeting at 9 a.m"),
        )
    }
}