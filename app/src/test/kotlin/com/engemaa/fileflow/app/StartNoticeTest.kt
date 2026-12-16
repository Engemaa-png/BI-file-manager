package com.engemaa.fileflow.app

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.feature.browser.StartNotice
import java.util.Locale
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The reasons a saved starting folder did not open, in each of the three languages.
 *
 * A server that opens somewhere other than where it was told to used to do it silently, in
 * English. These are the sentences that explain it, and this is the check that each one is
 * really translated rather than left in English.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StartNoticeTest {

    private fun words(id: Int, tag: String): String {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(tag))
        return context.createConfigurationContext(configuration).getString(id)
    }

    @Test
    fun `every reason has Arabic and German words of its own`() {
        StartNotice.entries.forEach { notice ->
            val english = words(notice.messageRes, "en")
            assertTrue("empty English for $notice", english.isNotBlank())
            assertNotEquals("no Arabic for $notice", english, words(notice.messageRes, "ar"))
            assertNotEquals("no German for $notice", english, words(notice.messageRes, "de"))
        }
    }

    @Test
    fun `the three reasons are three different sentences`() {
        val english = StartNotice.entries.map { words(it.messageRes, "en") }
        assertTrue(english.toSet().size == StartNotice.entries.size)
    }
}
