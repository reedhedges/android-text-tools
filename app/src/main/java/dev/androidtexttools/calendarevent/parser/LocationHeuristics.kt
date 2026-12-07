package dev.androidtexttools.calendarevent.parser

internal object LocationHeuristics {
    private val inRoomPattern = Regex("""(?i)\bin\s+(room\s+[\w\d]+)""")
    private val atTheVenuePattern = Regex("""(?i)\bat\s+the\s+([A-Za-z][\w\s]{0,40})""")
    private val atParkPattern = Regex("""(?i)\bat\s+([A-Za-z][\w\s]*(?:Park|Office|Therapy|Center))\b""")
    private val addressPattern = Regex(
        """(?i)\b\d{1,5}\s+[A-Za-z0-9][\w\s,]*\b(?:St|Street|Ave|Avenue|Rd|Road|Suite|Floor|MA|NY|CA)\b[^.]*""",
    )
    private val appointmentVenuePattern = Regex(
        """(?i)\bappointment with .+? at ([^,]+?)(?:,\s*[^,]+? Office)?,\s*on\s+(?:Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday)""",
    )

    fun extract(
        fullText: String,
        labeledLocation: String?,
        datetimeRemoved: String,
    ): String? {
        labeledLocation?.trim()?.takeIf { it.isNotEmpty() }?.let { return it.trimEnd('.') }

        appointmentVenuePattern.find(fullText)?.let {
            return it.groupValues[1].trim()
        }

        inRoomPattern.find(fullText)?.let {
            return it.groupValues[1].trim()
        }

        addressPattern.find(fullText)?.let {
            return it.value.trim().trimEnd('.')
        }

        val memorial = Regex("""(?i)\bat\s+(Memorial\s+Park)\s+at\s+""")
        memorial.find(fullText)?.let {
            return it.groupValues[1].trim()
        }

        atParkPattern.find(datetimeRemoved)?.let {
            return it.groupValues[1].trim()
        }

        atTheVenuePattern.find(fullText)?.let {
            val venue = it.groupValues[1].trim()
            if (!venue.matches(Regex("""(?i)\d.*"""))) {
                return venue.trimEnd('.')
            }
        }

        val vcc = Regex("""(?i)\bat\s+the\s+(VCC)!\s*$""")
        vcc.find(fullText)?.let { return it.groupValues[1] }

        return null
    }
}