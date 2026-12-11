package dev.androidtexttools.calendarevent.parser.datetime

/** Shared a.m./p.m./am/pm token used in clock and title cleanup patterns. */
internal object Meridiem {
    /**
     * Dotted forms first (trailing period optional) so "p.m" / "p.m." match before bare "pm".
     */
    const val PATTERN: String = """(?:a\.m\.?|p\.m\.?|am|pm)"""

    fun normalize(token: String): String = token.lowercase().replace(".", "")
}
