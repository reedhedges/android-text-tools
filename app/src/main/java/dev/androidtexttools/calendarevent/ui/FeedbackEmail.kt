package dev.androidtexttools.calendarevent.ui

import android.content.Intent
import android.net.Uri

internal object FeedbackEmail {
    private const val TEXT_MARKER_LINE = "--------------------"

    /**
     * Builds a mailto intent. The subject and optional body are set both as extras and in the
     * mailto URI, because mail apps read one or the other.
     *
     * [appText] is the text box contents when the user agrees to include them. When null, the
     * message still includes [feedbackPrompt] and blank lines for the user to type in.
     */
    fun intent(email: String, subject: String, feedbackPrompt: String, appText: String?): Intent {
        val messageBody = formatFeedbackBody(feedbackPrompt, appText)
        val mailto = buildString {
            append("mailto:")
            append(email)
            append("?subject=")
            append(Uri.encode(subject))
            append("&body=")
            append(Uri.encode(messageBody))
        }
        return Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse(mailto)
            putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, messageBody)
        }
    }

    fun formatFeedbackBody(feedbackPrompt: String, appText: String?): String =
        buildString {
            append(feedbackPrompt)
            append("\n\n\n")
            if (appText != null) {
                append(formatIncludedAppText(appText))
            }
        }

    /**
     * Wraps the text box contents with a clear start and end marker around the pasted text.
     */
    fun formatIncludedAppText(text: String): String =
        buildString {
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
