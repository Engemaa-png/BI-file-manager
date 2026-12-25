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
 * 2. "Move to bin" is the safe action and the permanent delete action is not.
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
    /**
     * Whether the rule has to be looked at with a dry run before it may be switched on.
     *
     * A rule that came from a template or a repository is not his yet: it is a shape he
     * has to see work on his own folders first. Set when such a rule is made, cleared by a
     * dry run, and never carried into a rule he wrote himself.
     */
    val needsDryRun: Boolean = false,
    /** Folders it watches, as readable absolute paths. */
    val folders: List<String> = emptyList(),
    /** Whether files in subfolders count as inside a watched folder. */
    val includeSubfolders: Boolean = true,
    val blocks: List<ConditionBlock> = emptyList(),
    val actions: List<AutomationAction> = emptyList(),
    val trigger: AutomationTrigger = AutomationTrigger.OnDemand,
    /**
     * Which files of a set the rule acts on, when it is about sets rather than single files.
     *
     * "Keep the newest APK" and "one of each duplicate" are this: the conditions find the files,
     * and the group decides how many of each thing the rule touches. Null means every match.
     */
    val grouping: GroupRule? = null,
    /**
     * The colour and the icon he gave the rule, so a list of them is read by eye.
     *
     * A colour is a plain ARGB value and an icon is a name from [RuleMarks], both null until he
     * chooses one. They change nothing about what a rule does, which is why they are allowed to
     * be missing: a rule with no mark is still a rule.
     */
    val colour: Int? = null,
    val icon: String? = null,
    /** Warn before a permanent delete; "do not warn me again" turns this off. */
    val warnBeforePermanentDelete: Boolean = true,
    /** When on, a file this rule already copied is never copied again. */
    val copyOnce: Boolean = true,
    /**
     * Stop the run, touching nothing, when more files match than this.
     *
     * A count far above what he expected is the sign of a rule about to touch the wrong
     * thing, and a rule that runs on its own has nobody to ask. Zero is off. The check
     * happens once, before the first action, so a stopped run has changed nothing.
     */
    val stopAbove: Int = 0,
    /** What a move does when the destination already holds that name. */
    val onNameTaken: OnNameTaken = OnNameTaken.REFUSE,
    /**
     * Which shape of rule this is, so a rule written by an older build can be read
     * and moved forward instead of being guessed at or dropped.
     */
    val schemaVersion: Int = SCHEMA_VERSION,
) {
    companion object {
        /** Bumped when a stored rule needs a migration to be read. */
        const val SCHEMA_VERSION = 1
    }
}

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

    /**
     * While the phone is charging.
     *
     * Android decides when charging-time work really runs, and it may hold it for a
     * maintenance window, so this is "at most once an hour, while charging", not a moment.
     * It never runs on battery, and it does not run at all if the phone is never charged.
     */
    data object OnCharge : AutomationTrigger

    /**
     * When the storage a watched folder sits on has less than [freeGigabytes] free.
     *
     * Android no longer tells apps that storage is low, so the app checks on its own clock,
     * at most every fifteen minutes. It is "when it is noticed", not "the moment it happens".
     */
    data class OnLowStorage(val freeGigabytes: Int = 2) : AutomationTrigger

    /**
     * When the folders hold more than [files] files.
     *
     * Every file counts, not only the ones the rule would match, and the count is taken on
     * the app's own clock rather than at the moment the folder filled up.
     */
    data class OnFileCount(val files: Int = 500) : AutomationTrigger

    /**
     * When an index scan finishes.
     *
     * A scan is the app's own walk of a folder tree, so this fires at the moment a scan
     * ends, in the app: a scan that finishes while the app is closed cannot fire anything,
     * and the next scan that finishes is the one that runs the rule.
     */
    data object AfterIndexScan : AutomationTrigger
}

/**
 * What happens when the folder a file is moving into already has that name.
 *
 * There is no "replace": writing over a file he did not name is the one outcome
 * he could not see coming, so it is not offered at all. Renaming the incoming file
 * keeps both, which is what a file manager does when a copy would collide.
 */
enum class OnNameTaken {
    REFUSE,
    RENAME_INCOMING,
}

/** Conditions joined by AND. [negate] flips the whole block. */
data class ConditionBlock(
    val conditions: List<Condition> = emptyList(),
    val negate: Boolean = false,
)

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
    /**
     * The file's content hash, when one has been worked out for it.
     *
     * Reading every file to hash it is expensive, so this is filled only for the
     * files a rule's other conditions already let through. A hash condition on a
     * file with no hash is not satisfied: "matches this content" cannot be true of
     * something whose content nobody read.
     */
    val contentHash: String? = null,
)
