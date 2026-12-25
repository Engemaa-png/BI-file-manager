package com.engemaa.fileflow.core.automation

/**
 * A run of a rule, kept after it finished.
 *
 * A result shown once and then thrown away cannot answer the question he will ask
 * later: what did this rule do last Tuesday, and which file did it refuse. The
 * record holds the rule's name and its schema version as they were at the start,
 * because a rule can be edited or deleted and its past runs still happened.
 *
 * Nothing here holds file contents, and no path is treated as a permanent identity
 * for a file: a path is what the run saw at the time.
 */
data class AutomationRun(
    val id: String,
    val ruleId: String,
    val ruleName: String,
    /** The rule schema the run was made with, so an old record can be read later. */
    val ruleSchemaVersion: Int,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val state: RunState = RunState.RUNNING,
    /** How many files the walk looked at, matched or not. */
    val looked: Int = 0,
    /** Folders the run was not allowed to look inside, so it never saw their files. */
    val unreadable: List<String> = emptyList(),
    val items: List<RunItem> = emptyList(),
) {
    /** Files the rule acted on, counted once each however many actions ran. */
    val matched: Int get() = items.map { it.path }.distinct().size

    val succeeded: Int get() = items.count { it.ok }

    val failed: Int get() = items.count { !it.ok }
}

/** One thing that happened to one file, or one thing that was refused. */
data class RunItem(
    val path: String,
    val action: String,
    val outcome: RunOutcome,
    val ok: Boolean,
)

/**
 * What a run did to one file, as facts rather than as a sentence.
 *
 * This module has no resources and no language: a record that stored the sentence "moved to
 * /Download" said English in every language, and a record kept for months said the language
 * of the build that wrote it rather than the one the phone is in now. So the record keeps
 * what happened - which thing was done, and the name or the count it was done with - and the
 * screen writes the line when it reads it.
 */
sealed interface RunOutcome {

    data class Moved(val to: String) : RunOutcome

    /** [attempts] is 2 or more when a retry is what made the copy work. */
    data class Copied(val to: String, val attempts: Int = 1) : RunOutcome

    data class Renamed(val to: String) : RunOutcome

    data class Tagged(val tag: String) : RunOutcome

    data object InBin : RunOutcome

    data object DeletedForGood : RunOutcome

    /**
     * The rule wanted the file deleted, so it went into the delete queue instead.
     *
     * Nothing has happened to the file: it is where it was, waiting for him to approve it,
     * reject it or say he is not sure. A rule never deletes on its own.
     */
    data object WaitingForApproval : RunOutcome

    data class InCollection(val name: String) : RunOutcome

    data object InFavourites : RunOutcome

    data class Compressed(val to: String) : RunOutcome

    data class Unpacked(val files: Int, val into: String, val failed: Int = 0) : RunOutcome

    data object ReportWritten : RunOutcome

    /** The rule stopped itself before touching anything, because too much matched. */
    data class StoppedAbove(val matched: Int, val limit: Int) : RunOutcome

    /** Words that were already made in the language that is on, such as a rebuild's report. */
    data class Said(val text: String) : RunOutcome

    /** A run recorded before outcomes were facts: its words are whatever that build wrote. */
    data class Legacy(val text: String) : RunOutcome

    data class Refused(val reason: RefusalReason) : RunOutcome
}

/** Why a run would not do something to a file, as a reason the screen can word. */
sealed interface RefusalReason {
    data object BinUnavailable : RefusalReason
    data object BinCopyKeptFileStays : RefusalReason
    data object BinSwitchedOff : RefusalReason
    data object DeleteFailed : RefusalReason

    /** There is nowhere to put a delete for approval, so the rule will not delete. */
    data object DeleteNeedsApproval : RefusalReason
    data object OriginalUnreadable : RefusalReason
    data class CopyMissing(val path: String) : RefusalReason
    data class CopyDifferentSize(val path: String) : RefusalReason
    data class CopyDifferentBytes(val path: String) : RefusalReason
    data object PatternLeftNameEmpty : RefusalReason
    data object NameNotUsable : RefusalReason
    data object NameTaken : RefusalReason
    data object RenameFailed : RefusalReason
    data object MoveNeedsFullPath : RefusalReason
    data object AlreadyInThatFolder : RefusalReason
    data object DestinationNotMade : RefusalReason
    data class CopySizeDiffers(val to: String) : RefusalReason
    data object CopyKeptOriginalStays : RefusalReason
    data class MoveFailed(val detail: String) : RefusalReason
    data object CopyNoDestination : RefusalReason
    data object AlreadyCopiedOnce : RefusalReason
    data object ReportNotWritten : RefusalReason
    data object ReportFolderNotMade : RefusalReason
    data class WouldCopyIntoWatched(val folder: String) : RefusalReason
    data class CopyFailed(val attempts: Int) : RefusalReason
    data object ZipFolderNotMade : RefusalReason
    data class ZipFailed(val detail: String) : RefusalReason
    data object UnpackFolderNotMade : RefusalReason
    data object ArchiveFolderNotMade : RefusalReason
    data object ArchiveHeldNothing : RefusalReason
    data class UnpackFailed(val detail: String) : RefusalReason
    data object TagNoName : RefusalReason
    data object TagsUnreachable : RefusalReason
    data object TagNotAdded : RefusalReason
    data object FavouritesUnreachable : RefusalReason
    data object FavouriteNotAdded : RefusalReason
    data object CollectionNoName : RefusalReason
    data object CollectionsUnreachable : RefusalReason
    data object CollectionNotAdded : RefusalReason
    data object NoIndexGroupChosen : RefusalReason
    data object ReindexUnavailable : RefusalReason

    /** The rebuild reported its own line, already in the language that is on. */
    data class ReindexFailed(val line: String) : RefusalReason

}

/**
 * How a run ended.
 *
 * [PARTIALLY_SUCCEEDED] is a state of its own rather than a kind of success: a run
 * that moved 19 files and refused 1 is not a run that worked, and saying so is the
 * whole point of keeping per-file results.
 */
enum class RunState {
    RUNNING,
    SUCCEEDED,
    PARTIALLY_SUCCEEDED,
    FAILED,
    CANCELLED,
    NEEDS_REVIEW,
}

object AutomationRuns {

    /**
     * The state the recorded items add up to.
     *
     * A run that matched files but recorded nothing about them is [RunState.NEEDS_REVIEW]
     * rather than a success: it means the record is incomplete, and claiming a clean run
     * from an incomplete record is the one answer that could hide a failure.
     */
    fun stateOf(
        matched: Int,
        items: List<RunItem>,
        unreadable: List<String> = emptyList(),
        watched: Int = 0,
    ): RunState {
        if (items.isEmpty()) {
            // Every folder refused is not a run that found nothing: it is a run that
            // was never allowed to look, and a permission problem must not read as a
            // clean result.
            if (watched > 0 && unreadable.size >= watched) return RunState.NEEDS_REVIEW
            return if (matched == 0) RunState.SUCCEEDED else RunState.NEEDS_REVIEW
        }
        val ok = items.count { it.ok }
        return when {
            ok == items.size -> RunState.SUCCEEDED
            ok == 0 -> RunState.FAILED
            else -> RunState.PARTIALLY_SUCCEEDED
        }
    }

    /** One line for a list: what happened, in the numbers a person cares about. */
    fun summary(run: AutomationRun): String {
        val state = when (run.state) {
            RunState.RUNNING -> "still running"
            RunState.SUCCEEDED -> "succeeded"
            RunState.PARTIALLY_SUCCEEDED -> "partly succeeded"
            RunState.FAILED -> "failed"
            RunState.CANCELLED -> "cancelled"
            RunState.NEEDS_REVIEW -> "needs a look"
        }
        if (run.items.isEmpty() && run.state == RunState.SUCCEEDED) {
            return "Nothing matched, so nothing was done"
        }
        val folders = if (run.unreadable.isEmpty()) {
            ""
        } else {
            ", " + run.unreadable.size + (if (run.unreadable.size == 1) " folder" else " folders") +
                " could not be read"
        }
        return run.matched.toString() + (if (run.matched == 1) " file, " else " files, ") +
            run.succeeded + " done, " + run.failed + " refused: " + state + folders
    }
}
