package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The round trip that matters: save some parts, lose everything, bring them back.
 *
 * It also checks the thing he asked for by choosing parts at all: a part he did not
 * save, or did not choose to bring back, is left exactly as it is.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppBackupRoundTripTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    private val twoRules = """[{"id":"a","name":"One"},{"id":"b","name":"Two"}]"""

    private fun clearEverything() {
        AppBackup.Part.entries.flatMap { it.preferences }.forEach {
            prefs(it).edit().clear().apply()
        }
    }

    @Test
    fun `the ticked parts come back after everything is lost`() {
        prefs("automation-rules").edit().putString("rules", twoRules).apply()
        prefs("bin-policy").edit().putBoolean("enabled", true).putInt("retention-days", 30).apply()
        prefs("catfe_theme").edit().putString("mode", "DARK").apply()

        val file = AppBackup.write(
            context = context,
            chosen = setOf(AppBackup.Part.AUTOMATIONS, AppBackup.Part.GENERAL),
        )

        clearEverything()
        assertNull(prefs("automation-rules").getString("rules", null))

        val result = AppBackup.restore(
            context = context,
            json = file,
            chosen = setOf(AppBackup.Part.AUTOMATIONS, AppBackup.Part.GENERAL),
        )

        assertFalse(result.refused)
        assertEquals(2, result.rules)
        assertEquals(twoRules, prefs("automation-rules").getString("rules", null))
        assertTrue(prefs("bin-policy").getBoolean("enabled", false))
        assertEquals(30, prefs("bin-policy").getInt("retention-days", 0))
        // The theme was not ticked for saving, so it is not in the file and not back.
        assertNull(prefs("catfe_theme").getString("mode", null))
    }

    @Test
    fun `a part in the file that he did not choose is left alone`() {
        prefs("automation-rules").edit().putString("rules", twoRules).apply()
        prefs("catfe_theme").edit().putString("mode", "DARK").apply()
        val file = AppBackup.write(
            context = context,
            chosen = setOf(AppBackup.Part.AUTOMATIONS, AppBackup.Part.THEMES),
        )

        prefs("catfe_theme").edit().putString("mode", "LIGHT").apply()

        AppBackup.restore(
            context = context,
            json = file,
            chosen = setOf(AppBackup.Part.AUTOMATIONS),
        )

        assertEquals(twoRules, prefs("automation-rules").getString("rules", null))
        assertEquals("LIGHT", prefs("catfe_theme").getString("mode", null))
    }

    @Test
    fun `a setting the file never held survives`() {
        prefs("automation-rules").edit().putString("rules", twoRules).apply()
        val file = AppBackup.write(context, chosen = setOf(AppBackup.Part.AUTOMATIONS))

        prefs("row-details").edit().putString("fields", "size,date").apply()

        AppBackup.restore(context, file, chosen = setOf(AppBackup.Part.AUTOMATIONS))

        assertEquals("size,date", prefs("row-details").getString("fields", null))
    }

    @Test
    fun `choosing nothing changes nothing`() {
        prefs("automation-rules").edit().putString("rules", twoRules).apply()
        val file = AppBackup.write(context, chosen = setOf(AppBackup.Part.AUTOMATIONS))

        val result = AppBackup.restore(context, file, chosen = emptySet())

        assertTrue(result.refused)
        assertEquals(twoRules, prefs("automation-rules").getString("rules", null))
    }

    @Test
    fun `a file from a later version is not written over anything`() {
        prefs("automation-rules").edit().putString("rules", twoRules).apply()
        val future = """{"format":99,"parts":{"AUTOMATIONS":{"automation-rules":{"rules":"[]"}}}}"""

        val result = AppBackup.restore(context, future, chosen = setOf(AppBackup.Part.AUTOMATIONS))

        assertTrue(result.refused)
        assertEquals(twoRules, prefs("automation-rules").getString("rules", null))
    }
}
