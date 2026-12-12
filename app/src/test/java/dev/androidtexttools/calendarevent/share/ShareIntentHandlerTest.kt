package dev.androidtexttools.calendarevent.share

import android.content.Intent
import dev.androidtexttools.calendarevent.parser.ParsedEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ShareIntentHandlerTest {
    @Test
    fun isShareIntentOnlyForActionSend() {
        assertTrue(ShareIntentHandler.isShareIntent(Intent(Intent.ACTION_SEND)))
        assertFalse(ShareIntentHandler.isShareIntent(Intent(Intent.ACTION_MAIN)))
        assertFalse(ShareIntentHandler.isShareIntent(null))
    }

    @Test
    fun readPlainTextSendPayload() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Meeting on Friday at 3pm")
        }
        val payload = requireNotNull(ShareIntentHandler.readSendPayload(intent))
        assertEquals("Meeting on Friday at 3pm", payload.text)
        assertEquals(false, payload.isHtml)
    }

    @Test
    fun readHtmlSendSetsHtmlFlag() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_TEXT, "<p>Event <b>Friday</b></p>")
        }
        val payload = requireNotNull(ShareIntentHandler.readSendPayload(intent))
        assertTrue(payload.isHtml)
    }

    @Test
    fun readSendKeepsSubjectSeparateFromParseText() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Page Title From Firefox")
            putExtra(Intent.EXTRA_TEXT, "Doors open at 7pm")
        }
        val payload = requireNotNull(ShareIntentHandler.readSendPayload(intent))
        assertEquals("Doors open at 7pm", payload.text)
        assertEquals("Page Title From Firefox", payload.subject)
    }

    @Test
    fun readSendTreatsBlankSubjectAsNull() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "   ")
            putExtra(Intent.EXTRA_TEXT, "Doors open at 7pm")
        }
        val payload = requireNotNull(ShareIntentHandler.readSendPayload(intent))
        assertNull(payload.subject)
    }

    @Test
    fun withSubjectInDescriptionAppendsInParentheses() {
        val event = ParsedEvent(
            title = "Doors",
            description = "Doors open at 7pm",
            location = null,
            urls = emptyList(),
            startEpochMillis = 1L,
            endEpochMillis = 2L,
            allDay = false,
            hasResolvedCalendarDate = true,
        )
        val withSubject = ShareIntentHandler.withSubjectInDescription(event, "Page Title")
        assertEquals("Doors open at 7pm (Page Title)", withSubject.description)
        assertEquals(
            "Doors open at 7pm",
            ShareIntentHandler.withSubjectInDescription(event, null).description,
        )
        assertEquals(
            "Doors open at 7pm",
            ShareIntentHandler.withSubjectInDescription(event, "  ").description,
        )
    }

    @Test
    fun readSendReturnsNullForWrongActionOrEmptyBody() {
        assertNull(ShareIntentHandler.readSendPayload(Intent(Intent.ACTION_VIEW)))
        assertNull(
            ShareIntentHandler.readSendPayload(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "   ")
                },
            ),
        )
        assertNull(
            ShareIntentHandler.readSendPayload(
                Intent(Intent.ACTION_SEND).apply {
                    putExtra(Intent.EXTRA_TEXT, "body without mime type")
                },
            ),
        )
    }
}