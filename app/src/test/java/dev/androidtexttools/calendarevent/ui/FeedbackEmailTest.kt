package dev.androidtexttools.calendarevent.ui

import android.content.Intent
import android.net.MailTo
import androidx.test.core.app.ApplicationProvider
import dev.androidtexttools.calendarevent.BuildConfig
import dev.androidtexttools.calendarevent.R
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FeedbackEmailTest {
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun subjectNamesTheAppAndShortCommit() {
        val subject = context.getString(R.string.feedback_email_subject, "abc1234")
        assertEquals("Feedback from Calendar Event From Text abc1234", subject)
    }

    @Test
    fun buildConfigCommitMatchesGitShortHash() {
        val hash = gitShortCommit()
        assertEquals(hash, BuildConfig.GIT_SHORT_COMMIT)
        assertTrue(hash.matches(Regex("^[0-9a-f]+$")))
    }

    @Test
    fun intentOmitsAppTextWhenUserDeclines() {
        val prompt = context.getString(R.string.feedback_email_body_prompt)
        val expectedBody = FeedbackEmail.formatFeedbackBody(prompt, appText = null)
        val intent = FeedbackEmail.intent(
            email = "dogsbody@fastmail.com",
            subject = "Feedback from Calendar Event From Text abc1234",
            feedbackPrompt = prompt,
            appText = null,
        )
        assertEquals(Intent.ACTION_SENDTO, intent.action)
        assertEquals(
            "Feedback from Calendar Event From Text abc1234",
            intent.getStringExtra(Intent.EXTRA_SUBJECT),
        )
        assertEquals(expectedBody, intent.getStringExtra(Intent.EXTRA_TEXT))
        val mailTo = MailTo.parse(requireNotNull(intent.data).toString())
        assertEquals("dogsbody@fastmail.com", mailTo.to)
        assertEquals("Feedback from Calendar Event From Text abc1234", mailTo.subject)
        assertEquals(expectedBody, mailTo.body)
    }

    @Test
    fun formatIncludedAppTextAddsMarkersAroundTextBoxContents() {
        val text = "Lunch on Friday at noon\nBring notes"
        assertEquals(
            """Text Sent to App Follows
--------------------
Lunch on Friday at noon
Bring notes
--------------------
End Text""",
            FeedbackEmail.formatIncludedAppText(text),
        )
    }

    @Test
    fun formatFeedbackBodyStartsWithPrompt() {
        val prompt = "Please describe your feedback here:"
        val text = "event text"
        assertEquals(
            """Please describe your feedback here:


Text Sent to App Follows
--------------------
event text
--------------------
End Text""",
            FeedbackEmail.formatFeedbackBody(prompt, text),
        )
    }

    @Test
    fun intentUsesTextBoxContentsAsBodyWhenUserAgrees() {
        val prompt = context.getString(R.string.feedback_email_body_prompt)
        val text = "Lunch on Friday at noon\nBring notes"
        val expectedBody = FeedbackEmail.formatFeedbackBody(prompt, text)
        val intent = FeedbackEmail.intent(
            email = "dogsbody@fastmail.com",
            subject = "Feedback from Calendar Event From Text abc1234",
            feedbackPrompt = prompt,
            appText = text,
        )
        assertEquals(expectedBody, intent.getStringExtra(Intent.EXTRA_TEXT))
        val mailTo = MailTo.parse(requireNotNull(intent.data).toString())
        assertEquals(expectedBody, mailTo.body)
        assertEquals("Feedback from Calendar Event From Text abc1234", mailTo.subject)
    }

    private fun gitShortCommit(): String {
        val userDir = System.getProperty("user.dir") ?: error("user.dir is unset")
        val directory = generateSequence(File(userDir)) { it.parentFile }
            .first { File(it, ".git").exists() }
        val process = ProcessBuilder("git", "rev-parse", "--short", "HEAD")
            .directory(directory)
            .redirectErrorStream(true)
            .start()
        val hash = process.inputStream.bufferedReader().readText().trim()
        assertEquals(0, process.waitFor())
        return hash
    }
}
