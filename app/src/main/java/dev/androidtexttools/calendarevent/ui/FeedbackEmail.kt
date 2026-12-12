package dev.androidtexttools.calendarevent.ui

import android.content.Intent
import android.net.Uri

internal object FeedbackEmail {
    private const val TEXT_MARKER_LINE = "--------------------"

    /**
     * Builds a mailto intent. The subject and optional body are set both as extras and in the
     * mailto URI, because mail apps read one or the other.
     *
     * [body] is the text box contents when the user agrees to include them. A null body means
     * the user declined, so the message is opened with no body.
     */
    fun intent(email: String, subject: String, body: String?): Intent {
        val messageBody = body?.let { formatIncludedText(it) }
        val mailto = buildString {
            append("mailto:")
            append(email)
            append("?subject=")
            append(Uri.encode(subject))
            if (messageBody != null) {
                append("&body=")
                append(Uri.encode(messageBody))
            }
        }
        return Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse(mailto)
            putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            if (messageBody != null) {
                putExtra(Intent.EXTRA_TEXT, messageBody)
            }
        }
    }

    /**
     * Wraps the text box contents so the user has blank space above for their own notes,
     * then a clear start and end marker around the pasted text.
     */
    fun formatIncludedText(text: String): String =
        buildString {
            append("\n\n\n")
            append("Text Sent to App Follows\n")
            append(TEXT_MARKER_LINE)
            append('\n')
            append(text)
            append('\n')
            append(TEXT_MARKER_LINE)
            append('\n')
            append("End Text")
        }
}
