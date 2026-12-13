package com.engemaa.fileflow.app

import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.TextComparison
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
}
