package dev.androidtexttools.calendarevent.parser.datetime

/**
 * Recognizes common time-zone abbreviations in free-form English event text.
 * Ambiguous abbreviations (e.g. CST) map to the usual North American zones.
 */
internal object TimeZoneInText {
    data class Match(
        /** Abbreviation as written, normalized to upper case (e.g. EST). */
        val abbreviation: String,
        /** IANA zone id (e.g. America/New_York). */
        val zoneId: String,
        val range: IntRange,
    )

    /**
     * Known abbreviations → IANA ids. Longer tokens first so PDT wins over PT.
     * Short forms ET/CT/MT/PT are matched only after a clock time, or as ALL CAPS when stripping.
     */
    private val abbreviationToZone: List<Pair<String, String>> = listOf(
        "AKDT" to "America/Anchorage",
        "AKST" to "America/Anchorage",
        "HADT" to "Pacific/Honolulu",
        "HAST" to "Pacific/Honolulu",
        "AEDT" to "Australia/Sydney",
        "AEST" to "Australia/Sydney",
        "ACDT" to "Australia/Adelaide",
        "ACST" to "Australia/Adelaide",
        "AWST" to "Australia/Perth",
        "NZDT" to "Pacific/Auckland",
        "NZST" to "Pacific/Auckland",
        "CEST" to "Europe/Paris",
        "EEST" to "Europe/Bucharest",
        "WEST" to "Europe/Lisbon",
        "HDT" to "Pacific/Honolulu",
        "HST" to "Pacific/Honolulu",
        "EDT" to "America/New_York",
        "EST" to "America/New_York",
        "CDT" to "America/Chicago",
        "CST" to "America/Chicago",
        "MDT" to "America/Denver",
        "MST" to "America/Denver",
        "PDT" to "America/Los_Angeles",
        "PST" to "America/Los_Angeles",
        "ADT" to "America/Halifax",
        "AST" to "America/Halifax",
        "NDT" to "America/St_Johns",
        "NST" to "America/St_Johns",
        "BST" to "Europe/London",
        "CET" to "Europe/Paris",
        "EET" to "Europe/Bucharest",
        "MSK" to "Europe/Moscow",
        "WET" to "Europe/Lisbon",
        "GMT" to "UTC",
        "UTC" to "UTC",
        "IST" to "Asia/Kolkata",
        "JST" to "Asia/Tokyo",
        "KST" to "Asia/Seoul",
        "AET" to "Australia/Sydney",
        "ET" to "America/New_York",
        "CT" to "America/Chicago",
        "MT" to "America/Denver",
        "PT" to "America/Los_Angeles",
    )

    private val shortForms = setOf("ET", "CT", "MT", "PT")

    private val longAbbreviations: List<Pair<String, String>> =
        abbreviationToZone.filter { it.first !in shortForms }

    /** Pattern fragment for optional trailing zone after a clock/meridiem (includes short forms). */
    val ABBREVIATION_PATTERN: String =
        abbreviationToZone.joinToString("|") { Regex.escape(it.first) }

    /** Long abbreviations only — safe for standalone title stripping (case-insensitive). */
    private val longAbbreviationPattern: String =
        longAbbreviations.joinToString("|") { Regex.escape(it.first) }

    private val afterTimePattern = Regex(
        """(?i)^\s*($ABBREVIATION_PATTERN)(?![A-Za-z0-9])""",
    )

    private val longStandalonePattern = Regex(
        """(?i)(?<![A-Za-z0-9])($longAbbreviationPattern)(?![A-Za-z0-9])""",
    )

    /** Short forms only when written in ALL CAPS (avoids "Mt. Pleasant"). */
    private val shortCapsStandalonePattern = Regex(
        """(?<![A-Za-z0-9])(ET|CT|MT|PT)(?![A-Za-z0-9])""",
    )

    fun zoneIdFor(abbreviation: String): String? {
        val key = abbreviation.uppercase()
        return abbreviationToZone.firstOrNull { it.first == key }?.second
    }

    /**
     * Finds a zone abbreviation immediately after [afterIndex] in [text]
     * (optional whitespace, then the abbrev). Used after a parsed clock time.
     */
    fun findAfter(text: String, afterIndex: Int): Match? {
        if (afterIndex !in 0..text.length) return null
        val tail = text.substring(afterIndex)
        val match = afterTimePattern.find(tail) ?: return null
        val abbr = match.groupValues[1].uppercase()
        val zoneId = zoneIdFor(abbr) ?: return null
        val start = afterIndex + match.groups[1]!!.range.first
        val end = afterIndex + match.groups[1]!!.range.last
        return Match(abbreviation = abbr, zoneId = zoneId, range = start..end)
    }

    /** Prefer a zone attached to the match span; otherwise first long-form zone in the window. */
    fun findForDateTimeMatch(text: String, rangeStart: Int, rangeEndExclusive: Int): Match? {
        findAfter(text, rangeEndExclusive)?.let { return it }
        if (rangeStart in 0..text.length && rangeEndExclusive in rangeStart..text.length) {
            val window = text.substring(rangeStart, rangeEndExclusive)
            afterTimePattern.find(window)?.let { match ->
                val abbr = match.groupValues[1].uppercase()
                val zoneId = zoneIdFor(abbr) ?: return@let
                val start = rangeStart + match.groups[1]!!.range.first
                val end = rangeStart + match.groups[1]!!.range.last
                return Match(abbreviation = abbr, zoneId = zoneId, range = start..end)
            }
            longStandalonePattern.find(window)?.let { match ->
                val abbr = match.groupValues[1].uppercase()
                val zoneId = zoneIdFor(abbr) ?: return@let
                val start = rangeStart + match.range.first
                val end = rangeStart + match.range.last
                return Match(abbreviation = abbr, zoneId = zoneId, range = start..end)
            }
        }
        val padEnd = (rangeEndExclusive + 16).coerceAtMost(text.length)
        if (rangeEndExclusive < padEnd) {
            findAfter(text, rangeEndExclusive)?.let { return it }
        }
        return null
    }

    /** Removes known zone abbreviations from titles and similar display strings. */
    fun stripAbbreviations(text: String): String {
        var out = longStandalonePattern.replace(text, " ")
        out = shortCapsStandalonePattern.replace(out, " ")
        return out.replace(Regex("""\s+"""), " ").trim()
    }
}
