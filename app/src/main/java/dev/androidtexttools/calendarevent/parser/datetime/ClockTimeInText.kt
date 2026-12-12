package dev.androidtexttools.calendarevent.parser.datetime

internal data class ClockTime(
    val hour: Int,
    val minute: Int,
)

internal data class ClockTimeMatch(
    val time: ClockTime,
    val matchedText: String,
    val range: IntRange,
    val timeZoneAbbreviation: String? = null,
)

/**
 * Parses clock times such as "3pm", "around 3pm", "9:00 AM", "5 p.m.", "5pm EST",
 * and ranges such as "4-6pm" / "10:00 AM-11:00 AM".
 */
internal object ClockTimeInText {
    private val pattern = Regex(
        """(?i)(?:\baround\s+|\bat\s+)?(\d{1,2})(?::(\d{2}))?\s*(${Meridiem.PATTERN})(?![a-zA-Z0-9])(?:\s+(${TimeZoneInText.ABBREVIATION_PATTERN})(?![a-zA-Z0-9]))?""",
    )

    private val rangePattern = Regex(
        """(?i)\b(\d{1,2})(?::(\d{2}))?\s*-\s*(\d{1,2})(?::(\d{2}))?\s*(${Meridiem.PATTERN})(?![a-zA-Z0-9])(?:\s+(${TimeZoneInText.ABBREVIATION_PATTERN})(?![a-zA-Z0-9]))?""",
    )

    fun parse(text: String): ClockTime? = findMatch(text)?.let { toClock(it) }

    fun findMatch(text: String): MatchResult? = pattern.find(text)

    fun findAll(text: String): List<ClockTimeMatch> =
        pattern.findAll(text).mapNotNull { match ->
            val clock = toClock(match) ?: return@mapNotNull null
            ClockTimeMatch(
                time = clock,
                matchedText = match.value.trim(),
                range = match.range,
                timeZoneAbbreviation = timeZoneAbbreviation(match),
            )
        }.toList()

    /**
     * A single start–end clock range sharing one meridiem (e.g. "4-6pm").
     * Returns null when clocks are separate tokens instead.
     */
    fun findRange(text: String): Triple<ClockTime, ClockTime, MatchResult>? {
        val match = rangePattern.find(text) ?: return null
        val meridiem = match.groupValues[5]
        val startMinute = match.groupValues[2].toIntOrNull() ?: 0
        val endMinute = match.groupValues[4].toIntOrNull() ?: 0
        val startHour = to24Hour(match.groupValues[1].toIntOrNull() ?: return null, meridiem)
        val endHour = to24Hour(match.groupValues[3].toIntOrNull() ?: return null, meridiem)
        if (startHour !in 0..23 || endHour !in 0..23) return null
        if (startMinute !in 0..59 || endMinute !in 0..59) return null
        return Triple(ClockTime(startHour, startMinute), ClockTime(endHour, endMinute), match)
    }

    fun timeZoneAbbreviation(match: MatchResult): String? =
        match.groupValues.getOrNull(4)?.takeIf { it.isNotBlank() }?.uppercase()

    private fun toClock(match: MatchResult): ClockTime? {
        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        when (Meridiem.normalize(match.groupValues[3])) {
            "am" -> if (hour == 12) hour = 0
            "pm" -> if (hour != 12) hour += 12
        }
        if (hour !in 0..23 || minute !in 0..59) return null
        return ClockTime(hour, minute)
    }

    private fun to24Hour(hour12: Int, amPm: String): Int {
        var hour = hour12
        when (Meridiem.normalize(amPm)) {
            "am" -> if (hour == 12) hour = 0
            "pm" -> if (hour != 12) hour += 12
        }
        return hour
    }
}
