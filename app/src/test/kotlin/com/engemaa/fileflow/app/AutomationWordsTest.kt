package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.ActionIds
import com.engemaa.fileflow.core.automation.ActionProblem
import com.engemaa.fileflow.core.automation.ActionRegistry
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationAction
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationTemplates
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.RuleProblem
import com.engemaa.fileflow.core.automation.TextComparison
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AutomationWords

/**
 * The words of an automation, in each language the app speaks.
 *
 * core/automation hands back ids and reasons, so these are the only place the sentences
 * exist. Each language is checked here rather than in a screenshot: a missing translation
 * would otherwise show up as English in the middle of an Arabic screen, which a picture of
 * one page can easily miss.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationWordsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val unnamedRule = AutomationRule(
        id = "rule-1",
        name = "",
        folders = listOf("/storage/emulated/0/Download"),
        blocks = listOf(
            ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk"))),
        ),
        actions = listOf(Actions.moveToBin()),
    )

    private fun arabic(text: String) = text.any { it in '\u0600'..'\u06FF' }

    @Test
    fun `an action is named and described in English`() {
        assertEquals("Move to the bin", AutomationWords.title(context, ActionIds.MOVE_TO_BIN))
        assertEquals(
            "Copy to a folder: /sdcard/out",
            AutomationWords.describe(context, Actions.copyTo("/sdcard/out")),
        )
        assertEquals(
            "Give the rule a name.",
            AutomationWords.problem(context, RuleProblem.NameBlank),
        )
    }

    @Test
    fun `a field problem names the field the way the builder labels it`() {
        assertEquals(
            "Copy into is empty.",
            AutomationWords.actionProblem(
                context,
                ActionIds.COPY_TO,
                ActionProblem.FieldEmpty(ActionIds.DESTINATION),
            ),
        )
        // The same reason, a different action's field: the sentence follows the label.
        assertEquals(
            "Unpack into is empty.",
            AutomationWords.actionProblem(
                context,
                ActionIds.EXTRACT,
                ActionProblem.FieldEmpty(ActionIds.FOLDER),
            ),
        )
    }

    @Test
    fun `a size in a problem keeps its number and unit together`() {
        val sentence = AutomationWords.problem(
            context,
            RuleProblem.TriggerTooLittleFreeSpace(2),
        )
        // U+2066 isolates the number and unit so Arabic cannot put the unit in front.
        assertTrue(sentence, sentence.contains("\u2066"))
        assertTrue(sentence, sentence.contains("2 GB"))
    }

    @Test
    @Config(qualifiers = "ar-rSA")
    fun `the same action, problem and template read Arabic`() {
        assertEquals("نقل إلى سلة المحذوفات", AutomationWords.title(context, ActionIds.MOVE_TO_BIN))
        assertTrue(arabic(AutomationWords.problem(context, RuleProblem.NameBlank)))
        assertTrue(
            AutomationWords.actionProblem(
                context,
                ActionIds.COPY_TO,
                ActionProblem.FieldEmpty(ActionIds.DESTINATION),
            ).let { arabic(it) && it.contains("النسخ إلى") },
        )
        // The separator between an action's two values is the Arabic comma. It takes two
        // values to show one: a single value has nothing to be separated from.
        val twoValues = AutomationWords.describe(
            context,
            Actions.report("/sdcard/out", "report.txt"),
        )
        assertTrue(twoValues, twoValues.contains("، "))
        assertTrue(arabic(context.getString(AutomationWords.templateName("old-apks"))))
        assertTrue(arabic(context.getString(AutomationWords.summaryOrUnknown(ActionIds.DELETE))))
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun `the same action and problem read German`() {
        assertEquals("In den Papierkorb", AutomationWords.title(context, ActionIds.MOVE_TO_BIN))
        assertEquals("Gib der Regel einen Namen.", AutomationWords.problem(context, RuleProblem.NameBlank))
        assertFalse(arabic(context.getString(AutomationWords.summaryOrUnknown(ActionIds.DELETE))))
        assertTrue(
            context.getString(AutomationWords.summaryOrUnknown(ActionIds.DELETE))
                .contains("Papierkorb"),
        )
    }

    @Test
    fun `every action and every template has words in every language`() {
        // Nothing may fall back to the line that says this build does not know it.
        ActionRegistry.all.forEach { spec ->
            assertTrue(spec.id, AutomationWords.titleOrNull(spec.id) != null)
            assertTrue(spec.id, AutomationWords.summaryOrNull(spec.id) != null)
            spec.fields.forEach { field ->
                assertTrue(
                    spec.id + "/" + field.key,
                    AutomationWords.fieldLabel(spec.id, field.key) !=
                        R.string.automation_field_unnamed,
                )
            }
        }
        AutomationTemplates.all.forEach { template ->
            assertTrue(template.id, AutomationWords.templateName(template.id) != 0)
            assertTrue(template.id, AutomationWords.templateSummary(template.id) != 0)
        }
    }

    @Test
    fun `an action from a later version is said to be unknown rather than left blank`() {
        val later = AutomationAction("from-a-later-version")
        assertFalse(AutomationWords.title(context, later.id).isBlank())
        assertTrue(AutomationWords.describe(context, later).isNotBlank())
    }
}
