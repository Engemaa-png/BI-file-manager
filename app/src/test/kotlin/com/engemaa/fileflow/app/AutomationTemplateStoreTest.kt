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
import com.engemaa.fileflow.app.automation.AutomationTemplateStore
import com.engemaa.fileflow.app.automation.AutomationTransfer
import com.engemaa.fileflow.app.automation.SavedTemplate
import com.engemaa.fileflow.app.automation.TemplateManifest
import com.engemaa.fileflow.app.automation.storeImport
import com.engemaa.fileflow.app.automation.toRule

/**
 * Templates he saved himself.
 *
 * A saved template is a copy of a rule kept as a starting point: it survives a
 * restart, it opens as a switched-off rule of its own, and it never becomes a rule
 * that can run on its own.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationTemplateStoreTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun rule(id: String = "rule-1", name: String = "Tidy") = AutomationRule(
        id = id,
        name = name,
        folders = listOf("/storage/emulated/0/Download"),
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk")))),
        actions = listOf(Actions.moveToBin()),
    )

    private fun template(id: String, name: String = "Kept") = SavedTemplate(
        id = id,
        name = name,
        summary = "APKs into the bin",
        savedAtMillis = 1_700_000_000_000L,
        rule = rule(id = "from-" + id, name = name),
    )

    @Test
    fun `a saved template comes back with its rule`() {
        val store = AutomationTemplateStore(context)
        store.save(template("one", "Old APKs"))
        store.save(template("two", "Old pictures"))

        val back = store.read()

        assertEquals(listOf("Old APKs", "Old pictures"), back.map { it.name })
        assertEquals("APKs into the bin", back.first().summary)
        assertEquals("from-one", back.first().rule.id)
        assertTrue(back.first().rule.actions.any { it.id == "moveToBin" })
    }

    @Test
    fun `a template opens as a switched-off rule of its own`() {
        val store = AutomationTemplateStore(context)
        store.save(template("one", "Old APKs"))

        val opened = store.read().first().toRule()

        assertEquals("Old APKs", opened.name)
        assertFalse(opened.enabled)
        assertTrue(opened.id != "from-one")
        // Everything else is the rule he kept.
        assertEquals(store.read().first().rule.blocks, opened.blocks)
        assertEquals(store.read().first().rule.actions, opened.actions)
    }

    @Test
    fun `a saved template leaves as a rule file and comes back switched off`() {
        val kept = template("one", "Old APKs")

        val exported = AutomationTransfer.export(
            listOf(kept.rule.copy(name = kept.name)),
            "0.1.141",
        )
        val back = AutomationTransfer.import(exported.text)

        assertEquals(1, back.rules.size)
        assertEquals("Old APKs", back.rules.first().name)
        assertFalse(back.rules.first().enabled)
        assertEquals(kept.rule.blocks, back.rules.first().blocks)
    }

    @Test
    fun `what came from a repository is remembered, and a newer version shows`() {
        val store = AutomationTemplateStore(context)
        val entry = TemplateManifest.Entry(
            id = "old-apks",
            name = "Old APKs",
            summary = "",
            category = "Storage",
            version = 2,
            file = "templates/old-apks.json",
            schemaVersion = 1,
            minAppVersion = "0.1.0",
        )

        storeImport(store, "owner/repo", entry)

        val back = store.imported()
        assertEquals(1, back.size)
        assertEquals("owner/repo", back.first().repository)
        assertEquals("old-apks", back.first().templateId)
        assertEquals(2, back.first().version)

        // Importing the same template again replaces the record rather than adding one.
        storeImport(store, "owner/repo", entry.copy(version = 3))
        assertEquals(1, store.imported().size)
        assertEquals(3, store.imported().first().version)
    }

    @Test
    fun `deleting one template keeps the rest`() {
        val store = AutomationTemplateStore(context)
        store.save(template("one"))
        store.save(template("two"))

        store.delete("one")

        assertEquals(listOf("two"), store.read().map { it.id })
    }

    @Test
    fun `a stored entry whose rule cannot be read is dropped`() {
        context.getSharedPreferences("automation-templates", android.content.Context.MODE_PRIVATE)
            .edit()
            .putString(
                "templates",
                """{"format":1,"templates":[{"id":"good","name":"Good","summary":"s",
                   "savedAt":1,"rule":{"id":"r","name":"n","enabled":false,
                   "folders":["/storage/emulated/0/Download"],"blocks":[],
                   "actions":[]}},{"id":"bad","name":"Bad","summary":"s","savedAt":1}]}""",
            )
            .commit()

        val back = AutomationTemplateStore(context).read()

        assertEquals(listOf("good"), back.map { it.id })
    }
}
