package com.engemaa.fileflow.app

import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.TextComparison
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AutomationTransfer
import com.engemaa.fileflow.app.automation.ImportRefusal

/**
 * Rules leaving and coming back as a file.
 *
 * What comes in is from outside, so the tests are about what is refused as much as
 * about what is kept: a file from a newer build, a rule that arrives switched on,
 * and a file that is not one of ours at all.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationTransferTest {

    private fun rule(id: String, enabled: Boolean = true) = AutomationRule(
        id = id,
        name = "Tidy " + id,
        enabled = enabled,
        folders = listOf("/storage/emulated/0/Download"),
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk")))),
        actions = listOf(Actions.moveToBin(), Actions.notify()),
    )

    @Test
    fun `a contents condition survives the trip through a file`() {
        val hash = "d".repeat(64)
        val withHash = rule("hash").copy(
            blocks = listOf(ConditionBlock(listOf(Condition.Hash(hash)))),
        )
        val imported = AutomationTransfer.import(AutomationTransfer.export(listOf(withHash), "0.1.135").text)

        assertEquals(1, imported.rules.size)
        assertEquals(Condition.Hash(hash), imported.rules.first().blocks.first().conditions.first())
    }

    @Test
    fun `rules come back as they went out, switched off`() {
        val exported = AutomationTransfer.export(listOf(rule("one"), rule("two")), "0.1.130")
        val imported = AutomationTransfer.import(exported.text)

        assertEquals(2, exported.rules)
        assertEquals(2, imported.rules.size)
        assertTrue(imported.refused.isEmpty())
        assertTrue(imported.rules.all { !it.enabled })
        assertEquals("Tidy one", imported.rules.first().name)
        assertEquals(listOf("/storage/emulated/0/Download"), imported.rules.first().folders)
        assertTrue(imported.rules.first().actions.any { it.id == "moveToBin" })
    }

    @Test
    fun `a file from a newer build is refused whole, with the reason`() {
        val text = """{"format":99,"appVersion":"9.9","rules":[]}"""
        val imported = AutomationTransfer.import(text)
        assertTrue(imported.rules.isEmpty())
        assertEquals(ImportRefusal.FromNewerBuild, imported.refused.single())
    }

    @Test
    fun `a rule made by a newer build is refused on its own`() {
        val exported = AutomationTransfer.export(listOf(rule("one")), "0.1.130")
        // The same file with one rule claiming a schema this build does not know.
        val text = exported.text.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")
        val imported = AutomationTransfer.import(text)
        assertTrue(imported.rules.isEmpty())
        // The words are the screen's; what is decided here is that the rule did not come in.
        assertTrue(imported.refused.single() is ImportRefusal.RuleFromNewerBuild)
    }

    @Test
    fun `a file that is not a rule file is refused rather than guessed at`() {
        val imported = AutomationTransfer.import("not json at all")
        assertTrue(imported.rules.isEmpty())
        assertEquals(ImportRefusal.NotARuleFile, imported.refused.single())
    }

    @Test
    fun `a rule that arrives switched on is switched off`() {
        val exported = AutomationTransfer.export(listOf(rule("one", enabled = true)), "0.1.130")
        val imported = AutomationTransfer.import(exported.text)
        assertFalse(imported.rules.single().enabled)
    }

    @Test
    fun `the file holds rules and nothing else`() {
        val text = AutomationTransfer.export(listOf(rule("one")), "0.1.130").text
        assertFalse(text.contains("run", ignoreCase = true))
        assertFalse(text.contains("password", ignoreCase = true))
    }
}
