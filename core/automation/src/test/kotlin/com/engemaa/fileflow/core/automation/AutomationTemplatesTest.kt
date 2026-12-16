package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationTemplatesTest {

    @Test
    fun `the three templates the plan names are all there`() {
        assertEquals(
            listOf("old-apks", "screenshots", "by-date"),
            AutomationTemplates.all.map { it.id },
        )
    }

    @Test
    fun `every template says which kind it is`() {
        assertEquals(
            AutomationTemplates.all.size,
            AutomationTemplates.all.map { it.id }.distinct().size,
        )
        assertEquals(
            AutomationTemplates.Category.STORAGE,
            AutomationTemplates.byId("old-apks")!!.category,
        )
        assertEquals(
            AutomationTemplates.Category.ORGANIZATION,
            AutomationTemplates.byId("by-date")!!.category,
        )
    }

    @Test
    fun `old APKs is usable as it comes and watches the folder it was opened from`() {
        val rule = AutomationTemplates.byId("old-apks")!!.build("/storage/emulated/0/Download", "Old APKs")
        assertTrue(AutomationRules.problems(rule).isEmpty())
        // A template is not his rule yet: it arrives switched off, and needs a dry run
        // before it may be switched on.
        assertFalse(rule.enabled)
        assertTrue(rule.needsDryRun)
        assertEquals(listOf("/storage/emulated/0/Download"), rule.folders)
        assertEquals(AutomationTrigger.OnDemand, rule.trigger)
        assertTrue(rule.actions.any { it.id == ActionIds.MOVE_TO_BIN })
    }

    @Test
    fun `screenshots asks for a destination instead of guessing one`() {
        val rule = AutomationTemplates.byId("screenshots")!!.build("/storage/emulated/0/Pictures", "From a template")
        // A destination only he knows: the builder refuses it until he picks one.
        assertFalse(AutomationRules.problems(rule).isEmpty())
        assertTrue(
            AutomationRules.problems(rule).contains(
                RuleProblem.BadAction(
                    ActionIds.MOVE_TO,
                    ActionProblem.FieldEmpty(ActionIds.DESTINATION),
                ),
            ),
        )
    }

    @Test
    fun `organize by date sorts into the year and the month`() {
        val rule = AutomationTemplates.byId("by-date")!!.build("/storage/emulated/0/Pictures", "From a template")
        assertTrue(AutomationRules.problems(rule).isEmpty())
        val destination = rule.actions.single { it.id == ActionIds.MOVE_TO }
            .value(ActionIds.DESTINATION)
        assertTrue(destination.contains("{year}"))
        assertTrue(destination.contains("{month}"))
    }

    @Test
    fun `no template runs on its own`() {
        AutomationTemplates.all.forEach { template ->
            val rule = template.build("/storage/emulated/0/Download", "Old APKs")
            assertEquals(AutomationTrigger.OnDemand, rule.trigger)
        }
    }
}
