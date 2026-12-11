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
    private val trailingNamedPlacePattern = Regex(
        """(?i),\s*([A-Za-z][\w'’]*(?:\s+[A-Za-z][\w'’]*)*\s+(?:Cafe|Café|Library|Hall|Park|Office|Place|Terminal\s+[A-Z]))\s*\.?$""",
    )
    private val streetSuffix = """Street|St\.|St|Avenue|Ave\.|Ave|Road|Rd\.|Rd|Boulevard|Blvd\.|Blvd|Lane|Ln\.|Ln|Drive|Dr\.|Dr"""
    private val officeIsOnStreetPattern = Regex(
        """(?i)\b(?:[A-Za-z][\w'’]*\s+){0,3}(?:office|clinic|practice|building)\s+is\s+on\s+[A-Za-z0-9][\w'’]*(?:\s+[A-Za-z0-9][\w'’]*)*\s+(?:$streetSuffix)(?=\s|[.,;!?\"]|$)""",
    )
    private val onStreetPattern = Regex(
        """(?i)\bon\s+([A-Za-z0-9][\w'’]*(?:\s+[A-Za-z0-9][\w'’]*)*\s+(?:$streetSuffix))(?=\s|[.,;!?\"]|$)""",
    )
    /** "Event is in the Grand Hall" → location "Grand Hall". */
    private val isInTheLocationPattern = Regex(
        """(?i)\bis\s+in\s+the\s+([A-Za-z0-9][\w'’]*(?:\s+[A-Za-z0-9][\w'’]*){0,6}?)(?=\s+(?:on|at)\s+|\s*[.!?,;]|$)""",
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

        isInTheLocationPattern.find(fullText)?.let {
            return it.groupValues[1].trim().trimEnd('.')
        }

        inRoomPattern.find(fullText)?.let {
            return it.groupValues[1].trim()
        }

        addressPattern.find(fullText)?.let {
            return it.value.trim().trimEnd('.')
        }

        officeIsOnStreetPattern.find(fullText)?.let {
            return it.value.trim().trimEnd(',')
        }

        onStreetPattern.find(fullText)?.let {
            return "on ${it.groupValues[1].trim()}"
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

        trailingNamedPlacePattern.find(fullText.trim())?.let {
            return it.groupValues[1].trim().trimEnd('.')
        }

        return null
    }
}