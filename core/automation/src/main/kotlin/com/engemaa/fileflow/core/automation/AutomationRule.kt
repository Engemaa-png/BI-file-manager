package com.engemaa.fileflow.core.automation

/**
 * One automation the user wrote.
 *
 * A rule watches one or more folders and acts on what matches. The conditions
 * are grouped in blocks: conditions inside a block are joined by AND, and the
 * blocks are joined by OR, which is the shape he asked for (a block of three
 * joined by AND, another of two joined by AND, OR between the blocks). A block
 * can be negated, which is where NOT lives; a single comparison can also be
 * negative (is not, smaller than, does not contain), so the usual cases need no
 * second level of nesting.
 *
 * Two things are deliberately left open here until his answers arrive:
 *
 * 1. [trigger]. He named one if-option as the trigger, "when he presses run",
 *    so the only trigger for now is [AutomationTrigger.ON_DEMAND]. Scheduled
 *    runs would add cases here, not change anything else.
 * 2. [confirmPermanentDelete]. He lists "delete" and "move to bin" as separate
 *    actions, so delete means permanent. Whether a rule that deletes asks first
 *    is his call; until he makes it, the default asks, because a rule that
 *    deletes without a word is the one mistake a file manager must not make.
 */
data class AutomationRule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    /** Folders it watches, as readable absolute paths. */
    val folders: List<String> = emptyList(),
    /** Whether files in subfolders count as inside a watched folder. */
    val includeSubfolders: Boolean = true,
    val blocks: List<ConditionBlock> = emptyList(),
    val actions: List<AutomationAction> = emptyList(),
    val trigger: AutomationTrigger = AutomationTrigger.ON_DEMAND,
    val confirmPermanentDelete: Boolean = true,
)

/** When a rule runs. Only one answer exists so far: he presses run. */
enum class AutomationTrigger {
    ON_DEMAND,
}

/** Conditions joined by AND. [negate] flips the whole block. */
data class ConditionBlock(
    val conditions: List<Condition> = emptyList(),
    val negate: Boolean = false,
)

/** What a rule does to each file it matches. */
sealed interface AutomationAction {

    /** The safe one: the file goes to the app's bin, as a normal delete does. */
    data object MoveToBin : AutomationAction

    /** Permanent. Whether it asks first is [AutomationRule.confirmPermanentDelete]. */
    data object Delete : AutomationAction

    /** The same pattern language as a rename in the browser: {name}, {ext}, {n}. */
    data class Rename(val pattern: String) : AutomationAction

    /** Copies into [destination], a readable absolute folder path. */
    data class CopyTo(val destination: String) : AutomationAction
}

/**
 * One file, described for matching.
 *
 * It is not [com.engemaa.fileflow.core.model.StorageFile] because a provider id
 * says nothing about where a file sits, and both a folder condition and the
 * copy guard need the readable folder. The app builds one of these per file.
 */
data class AutomationFile(
    val id: String,
    val name: String,
    /** The folder it sits in, readable, e.g. /storage/emulated/0/Download. */
    val folderPath: String,
    val isDirectory: Boolean = false,
    val size: Long = 0L,
    /** Epoch millis, or null when the provider does not report a date. */
    val modifiedAt: Long? = null,
)
