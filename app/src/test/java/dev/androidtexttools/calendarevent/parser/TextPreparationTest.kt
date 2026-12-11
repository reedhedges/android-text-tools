package dev.androidtexttools.calendarevent.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextPreparationTest {
    @Test
    fun repairsHyphenSpaceSplitMonth() {
        assertEquals(
            "Keynote starts December 2 at 9:00 AM, Grand Hall.",
            TextPreparation.prepareForParsing("Keynote starts Dec- ember 2 at 9:00 AM, Grand Hall."),
        )
    }

    @Test
    fun repairsHyphenatedWeekday() {
        assertEquals(
            "haircut on Tuesday, March 10",
            TextPreparation.prepareForParsing("haircut on Tues-day, March 10"),
        )
    }

    @Test
    fun repairsSpacedMonth() {
        assertEquals(
            "picnic on August 15",
            TextPreparation.prepareForParsing("picnic on Aug ust 15"),
        )
    }

    @Test
    fun repairsEnDashSplitMonth() {
        assertEquals(
            "opens September 8",
            TextPreparation.prepareForParsing("opens Sep–tember 8"),
        )
    }

    @Test
    fun repairsMultiSpaceWeekday() {
        assertEquals(
            "on Wednesday at 8:15am",
            TextPreparation.prepareForParsing("on Wednes   day at 8:15am"),
        )
    }

    @Test
    fun repairsNewlineHyphenation() {
        assertEquals(
            "December",
            TextPreparation.repairBrokenCalendarWords("Dec-\nember"),
        )
    }

    @Test
    fun leavesUnbrokenWordsAlone() {
        val input = "Meeting on Tuesday, December 2"
        assertEquals(input, TextPreparation.repairBrokenCalendarWords(input))
    }

    @Test
    fun doesNotGlueUnrelatedWords() {
        val out = TextPreparation.prepareForParsing("See May later today")
        assertTrue(out.contains("May"))
        assertFalse(out.contains("Maylater", ignoreCase = true))
    }

    @Test
    fun removesUnusualPunctuationButKeepsCommonMarks() {
        assertEquals(
            "Meeting on Friday at 3pm in room 37!",
            TextPreparation.prepareForParsing("*** Meeting *** on Friday at 3pm in room <37>!"),
        )
    }

    @Test
    fun removesTildeCaretUnderscoreAndBraces() {
        assertEquals(
            "Coffee with Jon on Wednesday at 8:15am, Bluebird Cafe.",
            TextPreparation.prepareForParsing(
                "Coffee with Jon on Wednesday at 8:15am, Bluebird Cafe. ~~^^__{}[]",
            ),
        )
    }

    @Test
    fun keepsCommaPeriodQuestionExclamationAtDollarAmpersandDashParensColonQuotes() {
        val input = "What's up? Call Mary at 123-867-5309! Cost is \$10 & up (Suite 9): \"yes\"."
        assertEquals(
            input,
            TextPreparation.prepareForParsing(input),
        )
    }

    @Test
    fun softHyphenInsideMonthIsRemoved() {
        assertEquals(
            "December",
            TextPreparation.prepareForParsing("Dec\u00adember"),
        )
    }
}
