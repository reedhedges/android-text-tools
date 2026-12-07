package dev.androidtexttools.calendarevent.share

import android.content.Intent

object ShareIntentHandler {
    data class SharedPayload(
        val text: String,
        val isHtml: Boolean,
    )

    fun readSendPayload(intent: Intent?): SharedPayload? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val mimeType = intent.type ?: return null
        val isHtml = mimeType.contains("html", ignoreCase = true)
        val body = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (body.isEmpty()) return null
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
        val combined = when {
            subject.isEmpty() -> body
            body.contains(subject, ignoreCase = true) -> body
            else -> "$subject\n$body"
        }
        return SharedPayload(text = combined, isHtml = isHtml)
    }

    fun isShareIntent(intent: Intent?): Boolean =
        intent?.action == Intent.ACTION_SEND
}