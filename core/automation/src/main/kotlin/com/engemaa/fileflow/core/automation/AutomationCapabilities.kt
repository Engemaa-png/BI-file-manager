package com.engemaa.fileflow.core.automation

/**
 * Everything a rule can be made of in this build, in one place.
 *
 * A repository template can say which capabilities it needs, and a build that does not
 * have one refuses it with the name of what is missing instead of importing a rule that
 * would quietly do less than it says. The ids are the ones a stored rule uses, so this is
 * the same vocabulary a rule file speaks.
 *
 * The lists are checked against the sealed types by a test that has to be exhaustive, so a
 * new trigger or condition cannot be added without landing here too.
 */
object AutomationCapabilities {

    const val TRIGGER_ON_DEMAND = "onDemand"
    const val TRIGGER_FOLDER_CHANGE = "onFolderChange"
    const val TRIGGER_AT_TIME = "atTime"
    const val TRIGGER_EVERY_HOURS = "everyHours"
    const val TRIGGER_ON_CHARGE = "onCharge"
    const val TRIGGER_LOW_STORAGE = "lowStorage"
    const val TRIGGER_FILE_COUNT = "fileCount"
    const val TRIGGER_AFTER_SCAN = "afterIndexScan"

    const val CONDITION_NAME = "name"
    const val CONDITION_EXTENSION = "extension"
    const val CONDITION_FOLDER = "folderPath"
    const val CONDITION_SIZE = "size"
    const val CONDITION_MODIFIED = "modified"
    const val CONDITION_DELETION = "deletion"
    const val CONDITION_HASH = "hash"

    /** The triggers, by the id a rule file uses. */
    val triggers: List<String> = listOf(
        TRIGGER_ON_DEMAND,
        TRIGGER_FOLDER_CHANGE,
        TRIGGER_AT_TIME,
        TRIGGER_EVERY_HOURS,
        TRIGGER_ON_CHARGE,
        TRIGGER_LOW_STORAGE,
        TRIGGER_FILE_COUNT,
        TRIGGER_AFTER_SCAN,
    )

    /** The conditions, by the id a rule file uses. */
    val conditions: List<String> = listOf(
        CONDITION_NAME,
        CONDITION_EXTENSION,
        CONDITION_FOLDER,
        CONDITION_SIZE,
        CONDITION_MODIFIED,
        CONDITION_DELETION,
        CONDITION_HASH,
    )

    /** The actions, from the one open list an action declares itself in. */
    val actions: List<String> get() = ActionRegistry.all.map { it.id }

    /** Everything, for a message that has to name what a build can do. */
    val all: List<String> get() = triggers + conditions + actions

    /** The ids in [wanted] that this build does not have, in the order they were named. */
    fun missing(wanted: List<String>): List<String> {
        val known = all.toSet()
        return wanted.map { it.trim() }.filter { it.isNotEmpty() && it !in known }.distinct()
    }
}
