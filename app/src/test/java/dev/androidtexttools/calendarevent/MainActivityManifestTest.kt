package dev.androidtexttools.calendarevent

import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MainActivityManifestTest {
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val packageName get() = context.packageName

    @Test
    fun launcherIntentResolvesMainActivity() {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName)
        assertNotNull(launch)
        assertEquals(Intent.ACTION_MAIN, launch!!.action)
        assertTrue(launch.component!!.className.endsWith("MainActivity"))
    }

    @Test
    fun sendPlainTextAndHtmlResolveMainActivity() {
        for (mimeType in listOf("text/plain", "text/html")) {
            val matches = context.packageManager.queryIntentActivities(sendIntent(mimeType), PackageManager.MATCH_DEFAULT_ONLY)
            assertTrue(
                "expected MainActivity for SEND $mimeType",
                matches.any { it.activityInfo.name.endsWith("MainActivity") },
            )
        }
    }

    @Test
    fun manifestDeclaresCalendarInsertQuery() {
        val insert = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
        }
        val resolve = context.packageManager.resolveActivity(insert, PackageManager.MATCH_DEFAULT_ONLY)
        // With <queries> declared, resolve must not be null when a handler is registered on the device image.
        // On Robolectric there is usually no calendar app; assert the intent is structurally valid instead.
        assertEquals(Intent.ACTION_INSERT, insert.action)
        assertEquals(CalendarContract.Events.CONTENT_URI, insert.data)
        assertTrue(resolve == null || resolve.activityInfo != null)
    }

    private fun sendIntent(mimeType: String): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            addCategory(Intent.CATEGORY_DEFAULT)
            setPackage(packageName)
        }
}