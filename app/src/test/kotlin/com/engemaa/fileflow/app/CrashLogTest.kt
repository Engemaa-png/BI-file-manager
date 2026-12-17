package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.screens.CrashLog

/**
 * What the app keeps when it stops, so the next launch can say what happened.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrashLogTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `a crash is written down and read back on the next launch`() {
        assertNull(CrashLog.read(context))

        CrashLog.write(context, Thread.currentThread(), IllegalStateException("the language broke"))

        val trace = CrashLog.read(context)
        assertNotNull(trace)
        assertTrue(trace!!.contains("IllegalStateException"))
        assertTrue(trace.contains("the language broke"))
    }

    @Test
    fun `the entry says which build, which phone and which language`() {
        LanguageStore(context).remember(AppLanguage.GERMAN)

        CrashLog.write(context, Thread.currentThread(), IllegalStateException("language"))

        val trace = CrashLog.read(context)!!
        assertTrue(trace.contains("Catfe "))
        assertTrue(trace.contains("Android "))
        assertTrue(trace.contains("language: chosen=GERMAN"))
        assertTrue(trace.contains("pending=GERMAN"))
    }

    @Test
    fun `a trace is shown once and then forgotten`() {
        CrashLog.write(context, Thread.currentThread(), RuntimeException("once"))
        assertNotNull(CrashLog.read(context))

        CrashLog.clear(context)

        assertNull(CrashLog.read(context))
    }

    @Test
    fun `the newest crash is the one shown`() {
        CrashLog.write(context, Thread.currentThread(), RuntimeException("the first"))
        CrashLog.write(context, Thread.currentThread(), RuntimeException("the second"))

        assertTrue(CrashLog.read(context)!!.contains("the second"))
    }

    @Test
    fun `only the newest few are kept`() {
        repeat(5) { index ->
            CrashLog.write(context, Thread.currentThread(), RuntimeException("crash $index"))
        }

        val kept = java.io.File(context.filesDir, "crashes")
            .listFiles()!!
            .filter { it.name.startsWith("crash-") }

        assertTrue("kept " + kept.size, kept.size <= 3)
    }
}
