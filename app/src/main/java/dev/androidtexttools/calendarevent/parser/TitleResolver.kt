package dev.androidtexttools.calendarevent.parser

import dev.androidtexttools.calendarevent.CalendarEventDebugLog
import dev.androidtexttools.calendarevent.parser.datetime.Meridiem
import dev.androidtexttools.calendarevent.parser.datetime.TimeZoneInText

internal object TitleResolver {
    private val boilerplate = setOf(
        "now on sale!",
        "tickets for these performances are very limited!",
        "performances:",
        "reserve tickets here for show pairing 1:",
    )

    /** Text before ", on/for Monday, November …" / ", on Monday at …" style scheduling clauses. */
    private val leadingClauseBeforeOnWeekday = Regex(
        """(?is)^(.+?),\s*(?:on|for)\s+(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b""",
    )

    /** Promo copy where the real title is the line before "NOW ON SALE!" (newlines often collapsed to spaces). */
    private val titleBeforeNowOnSale = Regex("""(?is)^(.+?)\s+now on sale!(?=\s|$)""")

    private val monthDayRangeWithYearInText = Regex(
        """(?i)\b[A-Za-z]{3,9}\s+\d{1,2}-\d{1,2},\s*\d{4}\b""",
    )

    private val weekdayName = """monday|tuesday|wednesday|thursday|friday|saturday|sunday"""
    private val monthName =
        """january|february|march|april|may|june|july|august|september|october|november|december|jan|feb|mar|apr|jun|jul|aug|sep|sept|oct|nov|dec"""

    /** Scheduling lead-ins that belong with the date span, not the title. */
    private val dateLeadInBeforeFragment = """(?:will\s+be\s+on|is\s+this|is\s+on|is\s+the|this|on|for)"""
    private val ordinalDayFragment = Regex("""(?i)^\d{1,2}(?:st|nd|rd|th)?$""")
    private val theOrdinalDayFragment = Regex("""(?i)^(?:(?:on|for)\s+)?the\s+\d{1,2}(?:st|nd|rd|th)?$""")
    private val meridiem = Meridiem.PATTERN
    private val zoneAbbr = TimeZoneInText.ABBREVIATION_PATTERN
    private val optionalZone = """(?:\s+(?:$zoneAbbr)(?![a-zA-Z0-9]))?"""
    private val onOrFor = """(?:on|for)"""

    private data class StripRule(val label: String, val pattern: Regex)

    private val remainderStripRules: List<StripRule> = listOf(
        StripRule("is now scheduled…", Regex("""(?i)\bis now scheduled\b.*""")),
        StripRule("when:…", Regex("""(?i)\bwhen:.*""")),
        StripRule("where:…", Regex("""(?i)\bwhere:.*""")),
        StripRule("date: label", Regex("""(?i)\bdate:\s*""")),
        StripRule("month-day range with year", monthDayRangeWithYearInText),
        StripRule("is the Nth", Regex("""(?i)\bis the \d{1,2}(?:st|nd|rd|th)?\b""")),
        StripRule("on/for the Nth", Regex("""(?i)\b(?:on|for) the \d{1,2}(?:st|nd|rd|th)?\b""")),
        StripRule("the Nth", Regex("""(?i)\bthe \d{1,2}(?:st|nd|rd|th)?\b""")),
        StripRule("tomorrow/today/tonight", Regex("""(?i)\b(?:tomorrow|today|tonight)\b""")),
        StripRule(
            "lead-in + weekday",
            Regex("""(?i)\b(?:will\s+be\s+on|is\s+this|is\s+on|is\s+the|this)\s+(?:$weekdayName)\b"""),
        ),
        StripRule(
            "scheduling lead-in words",
            Regex("""(?i)\b(?:will\s+be\s+on|is\s+on|is\s+the|is\s+in\s+the)\b"""),
        ),
        StripRule("is this", Regex("""(?i)\bis this\b""")),
        StripRule(
            "on/for weekday + time",
            Regex(
                """(?i)\b$onOrFor\s+(?:$weekdayName)(?:\s+around)?\s+\d{1,2}(?::\d{2})?(?:\s*$meridiem)?(?![a-zA-Z0-9])$optionalZone""",
            ),
        ),
        StripRule(
            "on/for weekday, month day at time",
            Regex(
                """(?i)\b$onOrFor\s+(?:$weekdayName)\s*,\s*(?:$monthName)\.?\s+\d{1,2}(?:st|nd|rd|th)?\s+at\s+[\d:]+(?:\s*$meridiem)?(?![a-zA-Z0-9])$optionalZone""",
            ),
        ),
        StripRule(
            "weekday, month day",
            Regex(
                """(?i)\b(?:$onOrFor\s+)?(?:$weekdayName)\s*,\s*(?:$monthName)\.?\s+\d{1,2}(?:st|nd|rd|th)?\b""",
            ),
        ),
        StripRule("on/for weekday", Regex("""(?i)\b$onOrFor\s+(?:$weekdayName)\b""")),
        StripRule("weekday name", Regex("""(?i)\b(?:$weekdayName)\b""")),
        StripRule(
            "on/for month day",
            Regex("""(?i)\b(?:$onOrFor\s+)?(?:$monthName)\.?\s+\d{1,2}(?:st|nd|rd|th)?\b"""),
        ),
        StripRule("on/for relative day", Regex("""(?i)\b$onOrFor\s+(?:tomorrow|today|tonight)\b""")),
        StripRule(
            "around time",
            Regex("""(?i)\baround\s+\d{1,2}(?::\d{2})?(?:\s*$meridiem)?(?![a-zA-Z0-9])$optionalZone"""),
        ),
        StripRule(
            "at time",
            Regex("""(?i)\bat\s+\d{1,2}(?::\d{2})?(?:\s*$meridiem)?(?![a-zA-Z0-9])$optionalZone"""),
        ),
        StripRule(
            "from time range",
            Regex(
                """(?i)(?:\bfrom\s+)?(?<![a-zA-Z0-9])\d{1,2}(?::\d{2})?\s*-\s*\d{1,2}(?::\d{2})?\s*$meridiem(?![a-zA-Z0-9])$optionalZone""",
            ),
        ),
        StripRule(
            "clock + meridiem",
            Regex("""(?i)(?<![a-zA-Z0-9])\d{1,2}(?::\d{2})?\s*$meridiem(?![a-zA-Z0-9])$optionalZone"""),
        ),
        StripRule(
            "leftover dotted meridiem",
            Regex("""(?i)(?<![a-zA-Z0-9])(?:a\.m\.?|p\.m\.?)(?![a-zA-Z0-9])"""),
        ),
        StripRule("in room …", Regex("""(?i)\bin\s+room\s+[\w\d]+""")),
        StripRule(
            "call … at phone",
            Regex("""(?i)\bcall\s+[\w.]+\s+at\s+\d{3}[-.\s]?\d{3}[-.\s]?\d{4}\b.*"""),
        ),
    )

    fun resolve(
        fullText: String,
        explicitTitle: String?,
        labelTitle: String?,
        titleHint: String?,
        datetimeMatchTexts: List<String>,
        location: String?,
    ): String {
        explicitTitle?.takeIf { it.isNotBlank() }?.let {
            return finish(it, strategy = "explicit title")
        }
        labelTitle?.takeIf { it.isNotBlank() }?.let {
            return finish(it, strategy = "labeled title")
        }

        leadingClauseBeforeOnWeekday.find(fullText.trim())?.let { match ->
            val prefix = match.groupValues[1].trim()
            if (prefix.length >= 8) {
                CalendarEventDebugLog.d(
                    "title: strip scheduling clause after leading phrase; keep \"${prefix.take(80)}\"",
                )
                return finish(prefix, strategy = "leading clause before on/for weekday")
            }
        }

        titleBeforeNowOnSale.find(fullText.trim())?.let { match ->
            val prefix = match.groupValues[1].trim()
            if (prefix.length >= 3) {
                CalendarEventDebugLog.d("title: use text before NOW ON SALE")
                return finish(prefix, strategy = "before NOW ON SALE")
            }
        }

        titleHint?.takeIf { it.isNotBlank() }?.let {
            return finish(it, strategy = "html/title hint")
        }

        val isComing = Regex("""(?i)^(.+?)\s+is coming\b""").find(fullText.trim())
        if (isComing != null) {
            return finish(isComing.groupValues[1].trim(), strategy = "text before 'is coming'")
        }

        val dateOnlyHeader = Regex(
            """(?i)^(?:(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)\s*,\s*)?(?:january|february|march|april|may|june|july|august|september|october|november|december|jan|feb|mar|apr|jun|jul|aug|sep|sept|oct|nov|dec)\.?\s+\d{1,2}(?:st|nd|rd|th)?(?:,\s*\d{4})?\s*[!.]?$""",
        )
        val firstLineTitle = fullText.lineSequence()
            .map { it.trim() }
            .firstOrNull { line ->
                line.isNotEmpty() && boilerplate.none { line.equals(it, ignoreCase = true) } &&
                    !dateOnlyHeader.matches(line) &&
                    !Regex("""(?i)^(monday|tuesday|wednesday|thursday|friday|saturday|sunday).+@\s*\d""").containsMatchIn(line) &&
                    !Regex("""(?i)^[A-Za-z]{3,9}\s+\d{1,2}-\d{1,2}""").containsMatchIn(line)
            }
        if (firstLineTitle != null && fullText.lineSequence().count { it.isNotBlank() } > 1) {
            if (firstLineTitle.length <= CalendarTitle.MAX_LENGTH) {
                return finish(firstLineTitle, strategy = "first non-boilerplate line")
            }
        }

        CalendarEventDebugLog.d("title: strategy=strip scheduling fragments from full text")
        var remainder = fullText
        for (fragment in datetimeMatchTexts.filter { it.isNotBlank() }) {
            val before = remainder
            remainder = removeDatetimeFragment(remainder, fragment)
            if (remainder != before) {
                CalendarEventDebugLog.d("title: strip datetime fragment \"$fragment\"")
            }
        }
        location?.let { loc ->
            val before = remainder
            remainder = removeLocationFragment(remainder, loc)
            if (remainder != before) {
                CalendarEventDebugLog.d("title: strip location \"$loc\"")
            }
        }
        for (rule in remainderStripRules) {
            val before = remainder
            remainder = remainder.replace(rule.pattern, " ")
            if (remainder != before) {
                CalendarEventDebugLog.d("title: strip ${rule.label}")
            }
        }
        val beforeUrls = remainder
        remainder = UrlIdentifier.stripAll(remainder)
        if (remainder != beforeUrls) {
            CalendarEventDebugLog.d("title: strip urls")
        }
        val beforeZones = remainder
        remainder = TimeZoneInText.stripAbbreviations(remainder)
        if (remainder != beforeZones) {
            CalendarEventDebugLog.d("title: strip timezone abbreviations")
        }
        remainder = remainder
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.', '-', '—', '!', ',', ';', ' ')
        if (remainder.length >= 3) {
            return finish(remainder, strategy = "remainder after stripping")
        }
        CalendarEventDebugLog.d("title: remainder too short; using default \"New event\"")
        return "New event"
    }

    private fun removeDatetimeFragment(text: String, fragment: String): String {
        val trimmed = fragment.trim()
        if (trimmed.isBlank()) return text
        val escaped = Regex.escape(trimmed)
        var out = text
        // Fragment may already include "on/for …" (NamedWeekday); still drop "is"/"will be" before it.
        if (trimmed.matches(Regex("""(?i)(?:on|for)\b.+"""))) {
            out = out.replace(Regex("""(?i)\b(?:will\s+be|is)\s+$escaped\b"""), " ")
        }
        // "is the 14th" when match is "the 14th" or "on/for the 14th".
        if (theOrdinalDayFragment.matches(trimmed)) {
            out = out.replace(Regex("""(?i)\bis\s+$escaped\b"""), " ")
        }
        // "is the 14th" when match is bare "14th".
        if (ordinalDayFragment.matches(trimmed)) {
            out = out.replace(Regex("""(?i)\b(?:is\s+the|the|(?:on|for)\s+the)\s+$escaped\b"""), " ")
        }
        out = out.replace(Regex("""(?i)\b(?:$dateLeadInBeforeFragment)\s+$escaped(?!\w)"""), " ")
        out = out.replace(Regex("""(?i)\b$escaped(?!\w)"""), " ")
        return out
    }

    private fun removeLocationFragment(text: String, location: String): String {
        val trimmed = location.trim()
        if (trimmed.isBlank()) return text
        val escaped = Regex.escape(trimmed)
        var out = text
        out = out.replace(Regex("""(?i)\bis\s+in\s+the\s+$escaped\b"""), " ")
        out = out.replace(Regex("""(?i)\bin\s+the\s+$escaped\b"""), " ")
        out = out.replace(trimmed, " ")
        return out
    }

    private fun finish(raw: String, strategy: String): String {
        CalendarEventDebugLog.d("title: strategy=$strategy candidate=\"${raw.take(120)}\"")
        val formatted = CalendarTitle.format(raw)
        CalendarEventDebugLog.d("title: final=\"$formatted\"")
        return formatted
    }
}
