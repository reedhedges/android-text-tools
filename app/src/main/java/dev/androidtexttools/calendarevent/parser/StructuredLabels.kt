package dev.androidtexttools.calendarevent.parser

internal data class LabelSplit(
    val title: String?,
    val datetimeSegment: String,
    val location: String?,
    val explicitTitle: String?,
)

internal object StructuredLabels {
    private val whenWherePattern = Regex(
        """(?is)^(.+?)\s+when:\s*(.+?)\s+where:\s*(.+?)\.?\s*$""",
    )
    private val dateLabelPattern = Regex(
        """(?is)^date:\s*(.+?)\s*-\s*(.+)$""",
    )

    fun split(text: String): LabelSplit {
        whenWherePattern.matchEntire(text.trim())?.let { match ->
            return LabelSplit(
                title = match.groupValues[1].trim(),
                datetimeSegment = match.groupValues[2].trim(),
                location = match.groupValues[3].trim().trimEnd('.'),
                explicitTitle = null,
            )
        }
        dateLabelPattern.matchEntire(text.trim())?.let { match ->
            return LabelSplit(
                title = null,
                datetimeSegment = match.groupValues[1].trim(),
                location = null,
                explicitTitle = match.groupValues[2].trim(),
            )
        }
        return LabelSplit(
            title = null,
            datetimeSegment = text,
            location = null,
            explicitTitle = null,
        )
    }
}