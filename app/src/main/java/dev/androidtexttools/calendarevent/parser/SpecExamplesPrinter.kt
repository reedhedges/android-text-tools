package dev.androidtexttools.calendarevent.parser

import java.time.ZoneId
import java.util.Locale
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone

/**
 * Renders parse results for every example in [Calendar_Event_From_Text.md].
 */
object SpecExamplesPrinter {
    data class SpecExample(
        val label: String,
        val text: String,
        val isHtml: Boolean = false,
    )

    val examples: List<SpecExample> = listOf(
        SpecExample("Tomorrow + room", "Tomorrow at 5pm in room 37"),
        SpecExample("Date: label", "Date: 12/20/2026 11:30 AM - Foo Deadline"),
        SpecExample(
            "When / Where labels",
            "Super Important Event When: Sunday, December 6 at 9:00 AM Where: 65 Foobar St, Suite 9 (Third Floor), Boston MA.",
        ),
        SpecExample("Ordinal day", "Wendy will give you a call on the 7th at 4pm"),
        SpecExample(
            "Friday + phone distractor",
            "quick check in on Friday around 3pm. Call Mary at 123-867-5309.",
        ),
        SpecExample("Nov range + VCC", "Don't miss this event Sunday Nov. 29th 4-6pm at the VCC!"),
        SpecExample("No calendar date (time only)", "Tree Lighting at Memorial Park at 5pm."),
        SpecExample(
            "Multi-day promo",
            """
            'Berg New Works Tickets
            NOW ON SALE!

            March 18-21, 2027
            Tickets for these performances are very limited!
            """.trimIndent(),
        ),
            SpecExample(
                "Two performances + URL (multiple dates — should not pick one)",
            """
            Performances:
             Thursday, March 18 @ 8 pm
             Saturday, March 20 @ 2 pm

            Reserve Tickets Here for Show Pairing 1: https://ci.ovationtix.com/34754/production/1297479
            """.trimIndent(),
        ),
        SpecExample(
            "HTML appointment email",
            """
            <br>
            Your appointment with Christine at Keene Massage Therapy, Keene Office, on
            Monday, November 23 at 11:00 AM is now scheduled. I look forward to seeing
            you!&nbsp;<br>
            <br>
            You can visit <a href="http://someurlnowanonymized.com/foo&bar=baz?key=12345&something=somethingelse">this link</a> to view or modify your appointment.<div class="last"><br><div class="last">Cancellation (&amp; no show) policy: 50% fee charged i
            f less than 24 hr notice<br>
            <br>
            Thank you,<div class=""><br></div><div class="last"><br class="">
            Keene Massage Therapy<div class="last">&nbsp;keenemassagetherapy@gmail.com</div>
            """.trimIndent(),
            isHtml = true,
        ),
        SpecExample("Year elsewhere on line", "PyData Global 2026 is coming December 9–10"),
        SpecExample(
            "Weekday coffee + cafe",
            "Coffee with Jon on Wednesday at 8:15am, Bluebird Cafe.",
        ),
        SpecExample(
            "Month day recital",
            "The recital is May 3 at 2pm in the school auditorium.",
        ),
        SpecExample(
            "Haircut Tuesday March 10",
            "You're confirmed for a haircut on Tuesday, March 10 at 4:45 PM with Alex.",
        ),
        SpecExample(
            "Neighborhood meeting time range",
            "Neighborhood meeting, April 7, 6:30–8:00pm, town library.",
        ),
        SpecExample(
            "Ordinal appointment + doctor",
            "Mom's appointment is the 14th at 10:30, with Dr. Shah.  Office is on Elm Street.",
        ),
        SpecExample(
            "Flight arrives Sunday",
            "Flight arrives Sunday at 9:40pm, Terminal C.",
        ),
        SpecExample(
            "Game night Friday",
            "Game night Friday at 7pm at our place.",
        ),
        SpecExample(
            "Keynote December 2",
            "Keynote starts December 2 at 9:00 AM, Grand Hall.",
        ),
        SpecExample(
            "Hyphenated Dec- ember",
            "Keynote starts Dec- ember 2 at 9:00 AM, Grand Hall.",
        ),
        SpecExample(
            "Spaced Wednes day",
            "Coffee with Jon on Wednes   day at 8:15am, Bluebird Cafe.",
        ),
        SpecExample(
            "Hyphenated Tues-day",
            "You're confirmed for a haircut on Tues-day, March 10 at 4:45 PM with Alex.",
        ),
        SpecExample(
            "Spaced Aug ust",
            "Don't miss the picnic on Aug ust 15 at 1pm in the park.",
        ),
        SpecExample(
            "En-dash Sep–tember",
            "Conference opens Sep–tember 8 at 10:00 AM, Hall B.",
        ),
        SpecExample(
            "Stray markdown-ish punctuation",
            "*** Meeting *** on Friday at 3pm in room <37>! ~~confirm~~",
        ),
        SpecExample(
            "Service with dotted p.m.",
            "Service - Thursday, December 24 at 5 p.m.",
        ),
        SpecExample(
            "Jan. 12 from 5-6 p.m.",
            "Choir rehearsal Jan. 12 from 5-6 p.m.",
        ),
        SpecExample(
            "for Friday at 3pm",
            "Team sync for Friday at 3pm",
        ),
        SpecExample(
            "on March 3 at 10 a.m.",
            "Board meeting on March 3 at 10 a.m.",
        ),
    )

    fun render(
        reference: Instant = Instant.parse("2026-12-07T15:00:00Z"),
        zone: TimeZone = TimeZone.of("America/New_York"),
        locale: Locale = Locale.US,
        displayZoneId: ZoneId = ZoneId.of("America/New_York"),
    ): String = buildString {
        val options = ParseOptions(
            referenceInstant = reference,
            timeZone = zone,
            locale = locale,
            europeanDateOrder = false,
        )
        val parser = EventTextParser(options)
        examples.forEachIndexed { index, example ->
            val outcome = parser.parse(example.text, isHtml = example.isHtml)
            val event = when (outcome) {
                is ParseOutcome.Ready -> outcome.event
                is ParseOutcome.NoCalendarDate -> outcome.event
            }
            val insert = CalendarEventIntentMapper.fromParsed(event, outcome)
            appendLine()
            appendLine("========== Example ${index + 1} ==========")
            appendLine(example.label)
            appendLine("--- input ---")
            appendLine(example.text.trim())
            appendLine("--- parse outcome ---")
            appendLine(
                when (outcome) {
                    is ParseOutcome.Ready -> "Ready (calendar date resolved)"
                    is ParseOutcome.NoCalendarDate -> "NoCalendarDate: ${outcome.reason}"
                },
            )
            appendLine("--- Intent.ACTION_INSERT extras ---")
            appendLine(insert.formatForDisplay(displayZoneId))
        }
    }.trimEnd() + "\n"
}