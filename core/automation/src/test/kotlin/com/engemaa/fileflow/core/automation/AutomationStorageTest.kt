package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.read

/**
 * What counts as low storage.
 *
 * The threshold is the number he typed, in gigabytes, and "less than" is strict: exactly
 * the number he set is not low yet.
 */
class AutomationStorageTest {

    private val gigabyte = AutomationStorage.GIGABYTE

    @Test
    fun `less than the number he set is low, and exactly it is not`() {
        assertTrue(AutomationStorage.isLow(gigabyte - 1, 1))
        assertFalse(AutomationStorage.isLow(gigabyte, 1))
        assertFalse(AutomationStorage.isLow(gigabyte * 2, 1))

        assertTrue(AutomationStorage.isLow(gigabyte * 2 - 1, 2))
        assertFalse(AutomationStorage.isLow(gigabyte * 2, 2))
    }

    @Test
    fun `a threshold of zero or less still means one gigabyte`() {
        assertFalse(AutomationStorage.isLow(gigabyte, 0))
        assertTrue(AutomationStorage.isLow(gigabyte - 1, 0))
        assertTrue(AutomationStorage.isLow(gigabyte - 1, -5))
    }

    @Test
    fun `free space is read in whole gigabytes, rounded down`() {
        assertEquals(0L, AutomationStorage.wholeGigabytes(gigabyte - 1))
        assertEquals(1L, AutomationStorage.wholeGigabytes(gigabyte))
        assertEquals(3L, AutomationStorage.wholeGigabytes(gigabyte * 3 + gigabyte / 2))
        assertEquals(0L, AutomationStorage.wholeGigabytes(-10))
    }

    @Test
    fun `a low storage rule with no room named is refused`() {
        val rule = AutomationRule(
            id = "r",
            name = "Clean up",
            folders = listOf("/storage/emulated/0/Download"),
            blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk")))),
            actions = listOf(Actions.moveToBin()),
            trigger = AutomationTrigger.OnLowStorage(0),
        )

        assertTrue(
            AutomationRules.problems(rule)
                .contains(RuleProblem.TriggerTooLittleFreeSpace(0)),
        )
        assertTrue(
            AutomationRules.problems(rule.copy(trigger = AutomationTrigger.OnLowStorage(2))).isEmpty(),
        )
    }
}
