package dev.androidtexttools.calendarevent.share

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import dev.androidtexttools.calendarevent.CalendarEventDebugLog
import dev.androidtexttools.calendarevent.parser.ParsedEvent

object ShareIntentHandler {
    data class SharedPayload(
        val text: String,
        val isHtml: Boolean,
        /** Optional share subject; not used for parsing, only for calendar description. */
        val subject: String? = null,
    )

    fun readSendPayload(intent: Intent?): SharedPayload? {
        dumpSharedIntent(intent)
        if (intent?.action != Intent.ACTION_SEND) return null
        val mimeType = intent.type ?: return null
        val isHtml = mimeType.contains("html", ignoreCase = true)
        // Do not prepend EXTRA_SUBJECT to the parse body (choosers/page titles pollute titles).
        val body = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (body.isEmpty()) return null
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()?.takeIf { it.isNotEmpty() }
        return SharedPayload(text = body, isHtml = isHtml, subject = subject)
    }

    fun isShareIntent(intent: Intent?): Boolean =
        intent?.action == Intent.ACTION_SEND

    /** Appends non-empty share subject in parentheses to the event description. */
    fun withSubjectInDescription(event: ParsedEvent, subject: String?): ParsedEvent {
        val trimmed = subject?.trim().orEmpty()
        if (trimmed.isEmpty()) return event
        CalendarEventDebugLog.d("description: appending share subject in parentheses: \"$trimmed\"")
        return event.copy(description = "${event.description} ($trimmed)")
    }

    /** Logs every field/extra on the incoming share (or other) Intent for debugging. */
    fun dumpSharedIntent(intent: Intent?) {
        if (intent == null) {
            debugLog("intent is null")
            return
        }
        debugLog("========== shared Intent dump ==========")
        dumpLine("toString=$intent")
        dumpLine("action=${intent.action}")
        dumpLine("type=${intent.type}")
        dumpLine("data=${intent.data}")
        dumpLine("dataString=${intent.dataString}")
        dumpLine("scheme=${intent.scheme}")
        dumpLine("package=${intent.`package`}")
        dumpLine("component=${intent.component}")
        dumpLine("flags=0x${Integer.toHexString(intent.flags)}")
        dumpLine("categories=${intent.categories}")
        dumpLine("identifier=${if (Build.VERSION.SDK_INT >= 29) intent.identifier else "n/a"}")
        dumpLine("selector=${intent.selector}")
        dumpLine("sourceBounds=${intent.sourceBounds}")

        val clip = intent.clipData
        if (clip == null) {
            dumpLine("clipData=null")
        } else {
            dumpLine("clipData.description=${clip.description}")
            dumpLine("clipData.itemCount=${clip.itemCount}")
            for (i in 0 until clip.itemCount) {
                val item = clip.getItemAt(i)
                dumpLine("clipData[$i].text=${item?.text}")
                dumpLine("clipData[$i].htmlText=${item?.htmlText}")
                dumpLine("clipData[$i].uri=${item?.uri}")
                dumpLine("clipData[$i].intent=${item?.intent}")
            }
        }

        val extras = intent.extras
        if (extras == null) {
            dumpLine("extras=null")
        } else {
            dumpLine("extras.size=${extras.size()}")
            dumpBundle("extras", extras)
        }

        // Common share keys called out explicitly for easy grepping.
        dumpLine("EXTRA_TEXT=${intent.getCharSequenceExtra(Intent.EXTRA_TEXT)}")
        dumpLine("EXTRA_HTML_TEXT=${intent.getCharSequenceExtra(Intent.EXTRA_HTML_TEXT)}")
        dumpLine("EXTRA_SUBJECT=${intent.getStringExtra(Intent.EXTRA_SUBJECT)}")
        dumpLine("EXTRA_TITLE=${intent.getCharSequenceExtra(Intent.EXTRA_TITLE)}")
        dumpLine("EXTRA_EMAIL=${intent.getStringArrayExtra(Intent.EXTRA_EMAIL)?.contentToString()}")
        dumpLine("EXTRA_CC=${intent.getStringArrayExtra(Intent.EXTRA_CC)?.contentToString()}")
        dumpLine("EXTRA_BCC=${intent.getStringArrayExtra(Intent.EXTRA_BCC)?.contentToString()}")
        dumpLine("EXTRA_STREAM=${intent.streamExtra()}")
        debugLog("========== end shared Intent dump ==========")
    }

    private fun dumpLine(message: String) {
        debugLog("  $message")
    }

    private fun debugLog(message: String) {
        CalendarEventDebugLog.d(message)
    }

    private fun dumpBundle(prefix: String, bundle: Bundle) {
        for (key in bundle.keySet().sorted()) {
            val value = try {
                @Suppress("DEPRECATION")
                bundle.get(key)
            } catch (e: Exception) {
                "<error reading: ${e.message}>"
            }
            when (value) {
                null -> dumpLine("$prefix[$key]=null")
                is Bundle -> {
                    dumpLine("$prefix[$key]=Bundle(size=${value.size()})")
                    dumpBundle("$prefix[$key]", value)
                }
                is Array<*> -> dumpLine("$prefix[$key]=${value.contentToString()} (${value.javaClass.simpleName})")
                is IntArray -> dumpLine("$prefix[$key]=${value.contentToString()}")
                is LongArray -> dumpLine("$prefix[$key]=${value.contentToString()}")
                is BooleanArray -> dumpLine("$prefix[$key]=${value.contentToString()}")
                is ByteArray -> dumpLine("$prefix[$key]=byte[${value.size}]")
                is CharArray -> dumpLine("$prefix[$key]=${value.concatToString()}")
                is FloatArray -> dumpLine("$prefix[$key]=${value.contentToString()}")
                is DoubleArray -> dumpLine("$prefix[$key]=${value.contentToString()}")
                is ShortArray -> dumpLine("$prefix[$key]=${value.contentToString()}")
                else -> dumpLine("$prefix[$key]=$value (${value.javaClass.name})")
            }
        }
    }

    private fun Intent.streamExtra(): Any? =
        if (Build.VERSION.SDK_INT >= 33) {
            getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                ?: getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                ?: @Suppress("DEPRECATION") getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
        }
}
