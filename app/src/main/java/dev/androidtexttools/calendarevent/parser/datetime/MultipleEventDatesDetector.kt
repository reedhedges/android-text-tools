package dev.androidtexttools.calendarevent.parser.datetime

/**
 * Detects text that contains more than one schedulable event datetime (v1 does not pick among them).
 */
internal object MultipleEventDatesDetector {
    /** Weekday performance lines like "Thursday, March 18 @ 8 pm". */
    private val performanceDateTimePattern = Regex(
        """(?i)\b(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b[^@]{0,80}@\s*\d{1,2}\s*(?:am|pm)?""",
    )

    fun isAmbiguous(text: String): Boolean = countPerformanceDatetimes(text) >= 2

    fun countPerformanceDatetimes(text: String): Int = performanceDateTimePattern.findAll(text).count()
}