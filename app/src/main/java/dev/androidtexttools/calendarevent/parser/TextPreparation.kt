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

    fun prepareForParsing(text: String): String {
        return normalizeMonthAbbreviations(normalizeWhitespaceAndDashes(text))
    }
}