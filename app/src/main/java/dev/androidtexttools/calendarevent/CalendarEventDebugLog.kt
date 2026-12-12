package dev.androidtexttools.calendarevent

import android.util.Log

/** Shared debug logging; every message is prefixed for easy logcat filtering. */
object CalendarEventDebugLog {
    private const val TAG = "CalendarEventFromText"
    private const val PREFIX = "calendareventfromtext: "

    fun d(message: String) {
        try {
            Log.d(TAG, "$PREFIX$message")
        } catch (_: RuntimeException) {
            // android.util.Log is unmocked on plain JVM unit tests.
        }
    }
}
