package com.engemaa.fileflow.app

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.screens.holdsRes
import com.engemaa.fileflow.app.screens.describe
import com.engemaa.fileflow.app.screens.labelRes

/**
 * The words of a backup, in all three languages.
 *
 * The parts of a backup used to carry their English names and their English sentences on the
 * enum, which is how English reaches an Arabic screen. They are resource ids now, and this
 * checks that every part has a name and a sentence in each language, that no two parts share
 * a name, and that the sentence a restore writes is built rather than left in code.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupWordsTest {

    private fun resources(language: String) =
        ApplicationProvider.getApplicationContext<Context>().let { context ->
            val config = Configuration(context.resources.configuration)
            config.setLocale(Locale(language))
            context.createConfigurationContext(config).resources
        }

    @Test
    fun `every part is named, and says what it holds, in each language`() {
        listOf("en", "ar", "de").forEach { language ->
            val res = resources(language)
            val names = AppBackup.Part.entries.map { res.getString(it.labelRes()) }
            assertEquals(
                "no two parts share a name in " + language,
                AppBackup.Part.entries.size,
                names.toSet().size,
            )
            names.forEach { assertTrue("a name in " + language, it.isNotBlank()) }
            AppBackup.Part.entries.forEach { part ->
                assertTrue(
                    "what " + part.name + " holds, in " + language,
                    res.getString(part.holdsRes()).isNotBlank(),
                )
            }
        }
    }

    @Test
    fun `a restore says what it put back, in the language it is asked in`() {
        val arabic = resources("ar")
        val said = AppBackup.RestoreResult(
            written = listOf(AppBackup.Part.THEMES, AppBackup.Part.AUTOMATIONS),
            rules = 2,
            groups = 0,
            refused = false,
        ).describe(
            ApplicationProvider.getApplicationContext<Context>().let { context ->
                val config = Configuration(context.resources.configuration)
                config.setLocale(Locale("ar"))
                context.createConfigurationContext(config)
            },
        )
        assertTrue(
            "the Arabic name of a part is in the sentence",
            said.contains(arabic.getString(R.string.backup_part_themes)),
        )
        // Two rules is "قاعدتان" in Arabic, a word with no digit in it, so the count is
        // checked through the plural the language itself asks for.
        assertTrue(
            "the count is Arabic too",
            said.contains(arabic.getQuantityString(R.plurals.backup_rules, 2, 2)),
        )
        assertTrue("nothing of the English sentence is left", !said.contains("Put back"))
    }

    @Test
    fun `a file that holds nothing says so rather than listing nothing`() {
        assertEquals(
            AppBackup.Held.Empty,
            AppBackup.held(
                """{"format":2,"writtenAt":1,"parts":{}}""",
            ),
        )
    }
}
