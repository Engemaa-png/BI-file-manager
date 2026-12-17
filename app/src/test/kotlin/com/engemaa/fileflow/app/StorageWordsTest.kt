package com.engemaa.fileflow.app

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.feature.browser.ports.StorageWords
import java.util.Locale
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The sentences a failed storage call is shown with.
 *
 * A server that refused the sign-in, one that never answered, a key that changed and a
 * connection that dropped all used to arrive as one line about not being reachable. Each is
 * now its own kind with its own sentence, in English, Arabic and German.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StorageWordsTest {

    private val named = listOf(
        StorageErrorKind.SIGN_IN_REFUSED,
        StorageErrorKind.HOST_KEY_CHANGED,
        StorageErrorKind.NO_ANSWER,
        StorageErrorKind.CONNECTION_LOST,
        StorageErrorKind.TIMEOUT,
        StorageErrorKind.NOT_FOUND,
    )

    private fun words(id: Int, tag: String): String {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(tag))
        return context.createConfigurationContext(configuration).getString(id)
    }

    @Test
    fun `each failure has Arabic and German words of its own`() {
        named.forEach { kind ->
            val id = StorageWords.nameFor(kind)
            assertTrue("no sentence for $kind", id != null)
            val english = words(id!!, "en")
            assertTrue("empty English for $kind", english.isNotBlank())
            assertNotEquals("no Arabic for $kind", english, words(id, "ar"))
            assertNotEquals("no German for $kind", english, words(id, "de"))
        }
    }

    @Test
    fun `the failures are told apart from each other`() {
        val english = named.map { words(StorageWords.nameFor(it)!!, "en") }
        assertTrue(english.toSet().size == named.size)
    }

    @Test
    fun `a failure with no better name keeps what the provider said`() {
        assertNull(StorageWords.nameFor(StorageErrorKind.NAME_CONFLICT))
        val context: Context = ApplicationProvider.getApplicationContext()
        assertTrue(StorageWords.text(context, StorageErrorKind.NAME_CONFLICT, "said so") == "said so")
    }
}
