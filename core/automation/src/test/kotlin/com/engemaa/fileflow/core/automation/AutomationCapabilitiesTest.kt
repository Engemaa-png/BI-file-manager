package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The capability list is a contract with rule files and templates.
 *
 * The `when`s below are exhaustive, so adding a trigger or a condition to the engine stops
 * this test compiling until the inventory knows about it.
 */
class AutomationCapabilitiesTest {

    private fun idOf(trigger: AutomationTrigger): String = when (trigger) {
        AutomationTrigger.OnDemand -> AutomationCapabilities.TRIGGER_ON_DEMAND
        AutomationTrigger.OnFolderChange -> AutomationCapabilities.TRIGGER_FOLDER_CHANGE
        is AutomationTrigger.AtTime -> AutomationCapabilities.TRIGGER_AT_TIME
        is AutomationTrigger.EveryHours -> AutomationCapabilities.TRIGGER_EVERY_HOURS
        AutomationTrigger.OnCharge -> AutomationCapabilities.TRIGGER_ON_CHARGE
        is AutomationTrigger.OnLowStorage -> AutomationCapabilities.TRIGGER_LOW_STORAGE
        is AutomationTrigger.OnFileCount -> AutomationCapabilities.TRIGGER_FILE_COUNT
        AutomationTrigger.AfterIndexScan -> AutomationCapabilities.TRIGGER_AFTER_SCAN
    }

    private fun idOf(condition: Condition): String = when (condition) {
        is Condition.Name -> AutomationCapabilities.CONDITION_NAME
        is Condition.Extension -> AutomationCapabilities.CONDITION_EXTENSION
        is Condition.FolderPath -> AutomationCapabilities.CONDITION_FOLDER
        is Condition.Size -> AutomationCapabilities.CONDITION_SIZE
        is Condition.Modified -> AutomationCapabilities.CONDITION_MODIFIED
        is Condition.Deletion -> AutomationCapabilities.CONDITION_DELETION
        is Condition.Hash -> AutomationCapabilities.CONDITION_HASH
    }

    @Test
    fun `every trigger and condition is in the list`() {
        val triggers = listOf(
            AutomationTrigger.OnDemand,
            AutomationTrigger.OnFolderChange,
            AutomationTrigger.AtTime(7, 0),
            AutomationTrigger.EveryHours(6),
            AutomationTrigger.OnCharge,
            AutomationTrigger.OnLowStorage(2),
            AutomationTrigger.OnFileCount(10),
            AutomationTrigger.AfterIndexScan,
        ).map { idOf(it) }
        assertEquals(triggers.distinct().sorted(), AutomationCapabilities.triggers.sorted())

        val conditions = listOf(
            Condition.Name(TextComparison.IS, "a"),
            Condition.Extension(TextComparison.IS, "apk"),
            Condition.FolderPath(TextComparison.IS, "/x"),
            Condition.Size(NumberComparison.GREATER, 1),
            Condition.Modified(TimeComparison.OLDER_THAN, 1, AgeUnit.DAYS),
            Condition.Deletion(DeletionKind.IN_BIN),
            Condition.Hash("a".repeat(64)),
        ).map { idOf(it) }
        assertEquals(conditions.distinct().sorted(), AutomationCapabilities.conditions.sorted())
    }

    @Test
    fun `the actions are the ones the open list declares`() {
        assertEquals(
            ActionRegistry.all.map { it.id }.sorted(),
            AutomationCapabilities.actions.sorted(),
        )
    }

    @Test
    fun `a capability this build does not have is named`() {
        assertEquals(emptyList<String>(), AutomationCapabilities.missing(listOf("hash", "moveToBin")))
        assertEquals(
            listOf("cloudUpload", "triggersOnTheMoon"),
            AutomationCapabilities.missing(listOf("hash", "cloudUpload", "triggersOnTheMoon", "hash")),
        )
    }
}
