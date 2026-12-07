package dev.androidtexttools.calendarevent.parser

import java.io.File
import org.junit.Test

class SpecExamplesDemo {
    @Test
    fun printSpecExamplesAsCalendarInsertExtras() {
        val report = SpecExamplesPrinter.render()
        println(report)
        val out = File(buildDir, "reports/spec-examples.txt")
        out.parentFile?.mkdirs()
        out.writeText(report)
    }

    /** Gradle / Android unit tests expose module build dir here when running on JVM. */
    private val buildDir: File
        get() = File(System.getProperty("ANDROID_BUILD_OUT") ?: "build")
}