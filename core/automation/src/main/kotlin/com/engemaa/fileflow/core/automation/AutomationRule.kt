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
 * Three answers shape the fields below, all of them his:
 *
 * 1. [trigger] is his to choose per rule: pressing run, one specific time, every
 *    so many hours, or when something in the folder changes.
 * 2. "Move to bin" is the safe action and [AutomationAction.Delete] is permanent.
 *    A permanent delete warns before it runs unless he ticked "do not warn me
 *    again", which clears [warnBeforePermanentDelete].
 * 3. [copyOnce] is his per rule: when it is on, a file the rule already copied is
 *    never copied again, recognised by a hash kept for that rule. That memory is
 *    a guard, not a step: it stops a copy, it never adds one.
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
    val trigger: AutomationTrigger = AutomationTrigger.OnDemand,
    /** Warn before a permanent delete; "do not warn me again" turns this off. */
    val warnBeforePermanentDelete: Boolean = true,
    /** When on, a file this rule already copied is never copied again. */
    val copyOnce: Boolean = true,
)

/** When a rule runs. He chooses one of these per rule. */
sealed interface AutomationTrigger {

    /** He presses Run. Nothing runs on its own. */
    data object OnDemand : AutomationTrigger

    /** Once, at a time of day he picks. */
    data class AtTime(val hour: Int, val minute: Int) : AutomationTrigger

    /** Every so many hours, counted from when the rule was saved or last ran. */
    data class EveryHours(val hours: Int) : AutomationTrigger

    /** When something in a watched folder is added or changed. */
    data object OnFolderChange : AutomationTrigger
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

    /** Permanent. It warns first unless [AutomationRule.warnBeforePermanentDelete] is off. */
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
    /** Whether this file sits in the app's bin, which is what a bin condition reads. */
    val inBin: Boolean = false,
    /** Epoch millis of when it went into the bin, when that is known. */
    val inBinSince: Long? = null,
)
