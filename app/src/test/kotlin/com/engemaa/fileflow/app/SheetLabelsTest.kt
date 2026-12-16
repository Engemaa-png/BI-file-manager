package com.engemaa.fileflow.app

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import java.util.Locale
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The side sheet's own labels, in each of the three languages.
 *
 * He found the sheet English on an Arabic screen: the labels were written into the
 * code as sentences, so no language file could reach them. They are resources now,
 * and this is the check that each one really carries Arabic and German words rather
 * than the English ones left behind.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SheetLabelsTest {

    private val labels = listOf(
        R.string.sheet_go_to_path,
        R.string.sheet_storage,
        R.string.sheet_upload_from_phone,
        R.string.sheet_save_to_downloads,
        R.string.sheet_save_to_phone_folder,
        R.string.sheet_show_hidden,
        R.string.sheet_hide_hidden,
        R.string.sheet_copy_to,
        R.string.sheet_copy_to_server,
        R.string.sheet_allow_all_files,
        R.string.sheet_use_single_folder,
        R.string.sheet_use_all_files,
    )

    private fun words(id: Int, tag: String): String {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(tag))
        return context.createConfigurationContext(configuration).getString(id)
    }

    @Test
    fun `every sheet label has Arabic and German words of its own`() {
        labels.forEach { id ->
            val english = words(id, "en")
            val arabic = words(id, "ar")
            val german = words(id, "de")
            assertTrue("empty English for $id", english.isNotBlank())
            assertNotEquals("no Arabic for $id", english, arabic)
            assertNotEquals("no German for $id", english, german)
        }
    }

    @Test
    fun `the two ways of showing hidden files are told apart in Arabic`() {
        assertNotEquals(words(R.string.sheet_show_hidden, "ar"), words(R.string.sheet_hide_hidden, "ar"))
    }
}
