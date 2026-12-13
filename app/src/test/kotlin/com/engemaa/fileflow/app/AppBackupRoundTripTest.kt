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
 * The round trip that matters: save, lose everything, bring it back.
 *
 * The reading and writing of the file were tested on their own; this is the part a
 * person actually does, against real preferences on a real Android runtime, because a
 * backup that does not restore is worse than none.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppBackupRoundTripTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    private val twoRules = """[{"id":"a","name":"One"},{"id":"b","name":"Two"}]"""

    @Test
    fun `what was saved comes back after everything is lost`() {
        prefs("automation-rules").edit().putString("rules", twoRules).apply()
        prefs("bin-policy").edit().putBoolean("enabled", true).putInt("retention-days", 30).apply()
        prefs("catfe_theme").edit().putString("mode", "DARK").apply()

        val file = AppBackup.write(context)

        // The wipe: the phone was uninstalled, so every preference is gone.
        AppBackup.parts.forEach { prefs(it.preferences).edit().clear().apply() }
        assertNull(prefs("automation-rules").getString("rules", null))

        val result = AppBackup.restore(context, file)

        assertFalse(result.refused)
        assertEquals(2, result.rules)
        assertEquals(twoRules, prefs("automation-rules").getString("rules", null))
        assertTrue(prefs("bin-policy").getBoolean("enabled", false))
        assertEquals(30, prefs("bin-policy").getInt("retention-days", 0))
        assertEquals("DARK", prefs("catfe_theme").getString("mode", null))
    }

    @Test
    fun `a setting the file does not hold is left alone`() {
        prefs("automation-rules").edit().putString("rules", twoRules).apply()
        val file = AppBackup.write(context)

        // Something the file never held, saved after the backup was taken.
        prefs("row-details").edit().putString("fields", "size,date").apply()

        AppBackup.restore(context, file)

        assertEquals("size,date", prefs("row-details").getString("fields", null))
    }

    @Test
    fun `an empty file changes nothing`() {
        prefs("automation-rules").edit().putString("rules", twoRules).apply()
        val empty = """{"format":${AppBackup.FORMAT},"saved":{}}"""

        val result = AppBackup.restore(context, empty)

        assertTrue(result.refused)
        assertEquals(twoRules, prefs("automation-rules").getString("rules", null))
    }

    @Test
    fun `a file from a later version is not written over anything`() {
        prefs("automation-rules").edit().putString("rules", twoRules).apply()
        val future = """{"format":99,"saved":{"automation-rules":{"rules":"[]"}}}"""

        val result = AppBackup.restore(context, future)

        assertTrue(result.refused)
        assertEquals(twoRules, prefs("automation-rules").getString("rules", null))
    }
}
