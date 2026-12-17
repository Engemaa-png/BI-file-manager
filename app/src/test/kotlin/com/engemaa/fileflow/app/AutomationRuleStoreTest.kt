package com.engemaa.fileflow.app

import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.TextComparison
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AutomationRuleStore

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationRuleStoreTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun rule(id: String) = AutomationRule(
        id = id,
        name = "Tidy",
        folders = listOf("/storage/emulated/0/Download"),
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk")))),
        actions = listOf(Actions.notify("Catfe", "done")),
    )

    @Test
    fun `a saved rule comes back with its schema version`() {
        val store = AutomationRuleStore(context)
        store.write(listOf(rule("rule-1")))
        val back = store.read()
        assertEquals(1, back.size)
        assertEquals(AutomationRule.SCHEMA_VERSION, back.first().schemaVersion)
        assertEquals(2, store.format())
    }

    @Test
    fun `a charging trigger survives a save and a read`() {
        val store = AutomationRuleStore(context)
        store.write(listOf(rule("rule-1").copy(trigger = AutomationTrigger.OnCharge)))

        assertEquals(AutomationTrigger.OnCharge, store.read().first().trigger)
    }

    @Test
    fun `a low storage trigger keeps its number`() {
        val store = AutomationRuleStore(context)
        store.write(listOf(rule("rule-1").copy(trigger = AutomationTrigger.OnLowStorage(5))))

        assertEquals(AutomationTrigger.OnLowStorage(5), store.read().first().trigger)
    }

    @Test
    fun `a file count trigger keeps its number`() {
        val store = AutomationRuleStore(context)
        store.write(listOf(rule("rule-1").copy(trigger = AutomationTrigger.OnFileCount(250))))

        assertEquals(AutomationTrigger.OnFileCount(250), store.read().first().trigger)
    }

    @Test
    fun `an after a scan trigger survives a save and a read`() {
        val store = AutomationRuleStore(context)
        store.write(listOf(rule("rule-1").copy(trigger = AutomationTrigger.AfterIndexScan)))

        assertEquals(AutomationTrigger.AfterIndexScan, store.read().first().trigger)
    }

    @Test
    fun `a rule that still needs a dry run comes back knowing it`() {
        val store = AutomationRuleStore(context)
        store.write(listOf(rule("rule-1").copy(needsDryRun = true)))

        assertTrue(store.read().first().needsDryRun)
    }

    @Test
    fun `a contents condition survives a save and a read`() {
        val hash = "c".repeat(64)
        val withHash = rule("rule-hash").copy(
            blocks = listOf(ConditionBlock(listOf(Condition.Hash(hash)))),
        )
        val store = AutomationRuleStore(context)
        store.write(listOf(withHash))

        val back = store.read().first().blocks.first().conditions.first()
        assertEquals(Condition.Hash(hash), back)
    }

    @Test
    fun `a list written before there was a format still reads`() {
        // The shape earlier builds wrote: a bare array, and rules with no version.
        val earlier = """
            [{"id":"old-1","name":"Tidy","enabled":true,
              "folders":["/storage/emulated/0/Download"],
              "blocks":[{"negate":false,"conditions":[{"kind":"extension",
              "comparison":"IS","text":"apk"}]}],
              "actions":[{"id":"notify","values":{"title":"Catfe","message":"done"}}],
              "trigger":{"kind":"onDemand"}}]
        """.trimIndent()
        context.getSharedPreferences("automation-rules", android.content.Context.MODE_PRIVATE)
            .edit()
            .putString("rules", earlier)
            .commit()

        val back = AutomationRuleStore(context).read()
        assertEquals(1, back.size)
        assertEquals("old-1", back.first().id)
        assertEquals(AutomationRule.SCHEMA_VERSION, back.first().schemaVersion)
        assertTrue(back.first().actions.any { it.id == "notify" })
    }

    @Test
    fun `a save that changes a rule keeps the shape it had before`() {
        val store = AutomationRuleStore(context)
        val first = rule("rule-1")
        store.write(listOf(first))
        assertEquals(0, store.versions("rule-1").size)

        val changed = first.copy(name = "Tidy the downloads")
        store.write(listOf(changed))

        val versions = store.versions("rule-1")
        assertEquals(1, versions.size)
        assertEquals("Tidy", versions.single().rule.name)
        assertEquals("Tidy the downloads", store.read().single().name)
    }

    @Test
    fun `saving the same rule again does not fill the list with copies`() {
        val store = AutomationRuleStore(context)
        val first = rule("rule-1")
        store.write(listOf(first))
        store.write(listOf(first))
        store.write(listOf(first))
        assertEquals(0, store.versions("rule-1").size)
    }

    @Test
    fun `only the last ten shapes are kept`() {
        val store = AutomationRuleStore(context)
        store.write(listOf(rule("rule-1")))
        (1..15).forEach { index -> store.write(listOf(rule("rule-1").copy(name = "Tidy " + index))) }
        assertEquals(10, store.versions("rule-1").size)
        // Newest first: the name before the last save is at the top.
        assertEquals("Tidy 14", store.versions("rule-1").first().rule.name)
    }
}
