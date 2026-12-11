package dev.androidtexttools.calendarevent.parser

internal object TextPreparation {
    private val monthAbbrevFixes = listOf(
        Regex("""\bJan\.""", RegexOption.IGNORE_CASE) to "Jan",
        Regex("""\bFeb\.""", RegexOption.IGNORE_CASE) to "Feb",
        Regex("""\bMar\.""", RegexOption.IGNORE_CASE) to "Mar",
        Regex("""\bApr\.""", RegexOption.IGNORE_CASE) to "Apr",
        Regex("""\bMay\.""", RegexOption.IGNORE_CASE) to "May",
        Regex("""\bJun\.""", RegexOption.IGNORE_CASE) to "Jun",
        Regex("""\bJul\.""", RegexOption.IGNORE_CASE) to "Jul",
        Regex("""\bAug\.""", RegexOption.IGNORE_CASE) to "Aug",
        Regex("""\bSep\.""", RegexOption.IGNORE_CASE) to "Sep",
        Regex("""\bSept\.""", RegexOption.IGNORE_CASE) to "Sep",
        Regex("""\bOct\.""", RegexOption.IGNORE_CASE) to "Oct",
        Regex("""\bNov\.""", RegexOption.IGNORE_CASE) to "Nov",
        Regex("""\bDec\.""", RegexOption.IGNORE_CASE) to "Dec",
    )

    /** Full month and weekday names that may be split by line-break hyphenation. */
    private val calendarWords = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
        "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday",
    )

    private val brokenCalendarWordPatterns: List<Pair<Regex, String>> =
        calendarWords
            .sortedByDescending { it.length }
            .map { word ->
                // Optional hyphens/dashes/spaces between letters; only rewrite when a break is present.
                val optionalBreaks = word.map { Regex.escape(it.toString()) }
                    .joinToString("""[\s\-\u2013\u2014]*""")
                Regex("""(?i)(?<![A-Za-z])$optionalBreaks(?![A-Za-z])""") to word
            }

    /**
     * Common punctuation kept for prose, dates, phones, emails, and URLs.
     * Unusual marks such as &lt; &gt; ~ ^ _ * { } [ ] | \\ ` are dropped.
     */
    private val allowedPunctuation = setOf(
        ',', '.', '?', '!', '@', '$', '&', '-', '(', ')', ':', ';',
        '/', '#', '%', '+', '=',
        '\'', '"',
        '\u2018', '\u2019', '\u201C', '\u201D', // ‘ ’ “ ”
        '\u00AB', '\u00BB', // « »
        '\u2013', '\u2014', // – —
        '…',
    )

    fun normalizeWhitespaceAndDashes(text: String): String {
        var out = text.replace('\u00a0', ' ')
        out = out.replace(Regex("""[\u2013\u2014]"""), "-")
        out = out.replace(Regex("""\s+"""), " ").trim()
        return out
    }

    fun normalizeMonthAbbreviations(text: String): String {
        var out = text
        for ((pattern, replacement) in monthAbbrevFixes) {
            out = pattern.replace(out, replacement)
        }
        return out
    }

    /**
     * Drops unusual punctuation while keeping letters, digits, whitespace,
     * and common marks (comma, period, ?, !, @, $, &, -, (), :, quotes, etc.).
     */
    fun removeUnusualPunctuation(text: String): String {
        return buildString(text.length) {
            for (ch in text) {
                when {
                    ch.isLetterOrDigit() || ch.isWhitespace() -> append(ch)
                    ch in allowedPunctuation -> append(ch)
                }
            }
        }
    }

    /**
     * Rejoins month/weekday names split by hyphenation or stray spaces/dashes,
     * e.g. "Dec- ember" → "December", "Tues-day" → "Tuesday".
     */
    fun repairBrokenCalendarWords(text: String): String {
        var out = text
        for ((pattern, canonical) in brokenCalendarWordPatterns) {
            out = pattern.replace(out) { match ->
                val value = match.value
                val broken = value.any { ch ->
                    ch.isWhitespace() || ch == '-' || ch == '\u2013' || ch == '\u2014'
                }
                if (broken) canonical else value
            }
        }
        return out
    }

    fun prepareForParsing(text: String): String {
        var out = text.replace('\u00a0', ' ')
        out = removeUnusualPunctuation(out)
        out = repairBrokenCalendarWords(out)
        out = normalizeMonthAbbreviations(normalizeWhitespaceAndDashes(out))
        return out
    }
}
