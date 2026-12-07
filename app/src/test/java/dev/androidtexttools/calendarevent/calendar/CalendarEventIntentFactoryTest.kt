package dev.androidtexttools.calendarevent.calendar

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import dev.androidtexttools.calendarevent.TestFixtures
import dev.androidtexttools.calendarevent.parser.CalendarEventIntentMapper
import dev.androidtexttools.calendarevent.parser.EventTextParser
import dev.androidtexttools.calendarevent.parser.ParseOptions
import dev.androidtexttools.calendarevent.parser.ParseOutcome
import java.util.Locale
import kotlinx.datetime.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import kotlinx.datetime.TimeZone
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CalendarEventIntentFactoryTest {
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun createInsertIntentUsesActionInsertAndEventsUri() {
        val intent = requireNotNull(CalendarEventIntentFactory.createInsertIntent(TestFixtures.sampleTimedEvent()))
        assertEquals(Intent.ACTION_INSERT, intent.action)
        assertEquals(CalendarContract.Events.CONTENT_URI, intent.data)
    }

    @Test
    fun createInsertIntentCarriesCalendarContractExtras() {
        val event = TestFixtures.sampleTimedEvent()
        val intent = requireNotNull(CalendarEventIntentFactory.createInsertIntent(event))
        assertEquals(event.title, intent.getStringExtra(CalendarContract.Events.TITLE))
        assertEquals(event.description, intent.getStringExtra(CalendarContract.Events.DESCRIPTION))
        assertEquals(event.location, intent.getStringExtra(CalendarContract.Events.EVENT_LOCATION))
        assertEquals(event.startEpochMillis, intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, -1L))
        assertEquals(event.endEpochMillis, intent.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, -1L))
        assertEquals(false, intent.getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true))
    }

    @Test
    fun createInsertIntentOmitsParserDebugKeys() {
        val intent = requireNotNull(CalendarEventIntentFactory.createInsertIntent(TestFixtures.sampleTimedEvent()))
        val keys = intent.extras?.keySet().orEmpty()
        assertFalse(keys.any { it.startsWith("(") })
    }

    @Test
    fun createInsertIntentNullWhenNoResolvableDate() {
        val noDate = TestFixtures.sampleTimedEvent().copy(
            hasResolvedCalendarDate = false,
            startEpochMillis = null,
            endEpochMillis = null,
        )
        assertNull(CalendarEventIntentFactory.createInsertIntent(noDate))
    }

    @Test
    fun createInsertIntentMatchesMapperFromParser() {
        val options = ParseOptions(
            referenceInstant = Instant.parse("2026-12-07T15:00:00Z"),
            timeZone = TimeZone.of("America/New_York"),
            locale = Locale.US,
        )
        val text = "quick check in on Friday around 3pm. Call Mary at 123-867-5309."
        val outcome = EventTextParser(options).parse(text) as ParseOutcome.Ready
        val intent = requireNotNull(CalendarEventIntentFactory.createInsertIntent(outcome.event))
        val mapped = CalendarEventIntentMapper.fromParsed(outcome.event, outcome)
        mapped.extras.forEach { (key, expected) ->
            when (expected) {
                null -> assertFalse("unexpected extra $key", intent.hasExtra(key))
                is String -> assertEquals(expected, intent.getStringExtra(key))
                is Long -> assertEquals(expected, intent.getLongExtra(key, -1L))
                is Boolean -> assertEquals(expected, intent.getBooleanExtra(key, !expected))
                else -> assertEquals(expected.toString(), intent.getStringExtra(key))
            }
        }
    }

    @Test
    fun launchReturnsNoResolvableDateForIncompleteEvent() {
        val event = TestFixtures.sampleTimedEvent().copy(
            hasResolvedCalendarDate = false,
            startEpochMillis = null,
        )
        val result = CalendarEventIntentFactory.launchNewEvent(context, event)
        assertEquals(CalendarEventIntentFactory.LaunchResult.NoResolvableDate, result)
    }

    @Test
    fun launchReturnsNoCalendarAppWhenNothingResolves() {
        val result = CalendarEventIntentFactory.launchNewEvent(context, TestFixtures.sampleTimedEvent())
        assertEquals(CalendarEventIntentFactory.LaunchResult.NoCalendarApp, result)
    }

    @Test
    fun launchStartsActivityWhenCalendarHandlerRegistered() {
        val insertIntent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
        }
        val resolveInfo = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                name = "FakeCalendarActivity"
                packageName = "fake.calendar"
                exported = true
            }
        }
        Shadows.shadowOf(context.packageManager).addResolveInfoForIntent(insertIntent, resolveInfo)

        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val result = CalendarEventIntentFactory.launchNewEvent(activity, TestFixtures.sampleTimedEvent())
        assertEquals(CalendarEventIntentFactory.LaunchResult.Started, result)

        val started = Shadows.shadowOf(activity).nextStartedActivityForResult.intent
        assertEquals(Intent.ACTION_INSERT, started.action)
        assertEquals(CalendarContract.Events.CONTENT_URI, started.data)
        assertEquals("Team sync", started.getStringExtra(CalendarContract.Events.TITLE))
    }
}