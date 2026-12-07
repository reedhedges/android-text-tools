package dev.androidtexttools.calendarevent.parser.datetime

internal data class ClockTime(
    val hour: Int,
    val minute: Int,
)

/**
 * Parses clock times such as "3pm", "around 3pm", "9:00 AM".
 */
internal object ClockTimeInText {
    private val pattern = Regex(
        """(?i)(?:\baround\s+|\bat\s+)?(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b""",
    )

    fun parse(text: String): ClockTime? {
        val match = pattern.find(text) ?: return null
        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        when (match.groupValues[3].lowercase()) {
            "am" -> if (hour == 12) hour = 0
            "pm" -> if (hour != 12) hour += 12
        }
        if (hour !in 0..23 || minute !in 0..59) return null
        return ClockTime(hour, minute)
    }
}