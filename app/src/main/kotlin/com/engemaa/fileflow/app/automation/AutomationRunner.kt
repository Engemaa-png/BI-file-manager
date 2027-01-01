package com.engemaa.fileflow.app.automation

import com.engemaa.fileflow.core.automation.ActionIds
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationAction
import com.engemaa.fileflow.core.automation.AutomationCopyGuard
import com.engemaa.fileflow.core.automation.AutomationFile
import com.engemaa.fileflow.core.automation.AutomationHashes
import com.engemaa.fileflow.core.automation.AutomationMatcher
import com.engemaa.fileflow.core.automation.AutomationPlanner
import com.engemaa.fileflow.core.automation.ScanLimits
import com.engemaa.fileflow.core.automation.AutomationPaths
import com.engemaa.fileflow.core.automation.RuleProblem
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationRun
import com.engemaa.fileflow.core.automation.AutomationRuns
import com.engemaa.fileflow.core.automation.AutomationScan
import com.engemaa.fileflow.core.automation.QueuedForDeletion
import com.engemaa.fileflow.core.automation.RetryPolicy
import com.engemaa.fileflow.core.automation.RunItem
import com.engemaa.fileflow.core.automation.attempt
import com.engemaa.fileflow.core.automation.RunState
import com.engemaa.fileflow.core.automation.CopyMemory
import com.engemaa.fileflow.core.automation.OnNameTaken
import com.engemaa.fileflow.core.archive.ArchiveException
import com.engemaa.fileflow.core.archive.ArchiveLimits
import com.engemaa.fileflow.core.archive.ZipCreator
import com.engemaa.fileflow.core.archive.ZipExtractor
import com.engemaa.fileflow.core.archive.ZipSink
import com.engemaa.fileflow.core.archive.ZipSource
import com.engemaa.fileflow.core.bin.BinKeeper
import com.engemaa.fileflow.core.bin.BinKind
import com.engemaa.fileflow.core.bin.BinOutcome
import com.engemaa.fileflow.core.bin.BinTrigger
import com.engemaa.fileflow.core.model.FileNames
import com.engemaa.fileflow.core.model.LoggedEntry
import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.model.LoggedOperationKind
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.engemaa.fileflow.core.automation.RefusalReason
import com.engemaa.fileflow.core.automation.RunOutcome

/**
 * Where a rule's deletes go, so the runner can be tested without Android.
 *
 * A run never deletes: it hands the file to the queue, which is inside the bin, and he decides.
 */
internal interface DeleteQueueSink {
    /** Adds one file the rule wants deleted, unless he already refused it. */
    fun add(entry: QueuedForDeletion)
}

/** Where the copy-once memory lives, so the runner can be tested without Android. */
internal interface CopyMemoryStore {
    fun memory(): CopyMemory
    fun saveMemory(memory: CopyMemory)
}

/**
 * Rebuilding one index group from inside a run.
 *
 * A run-level action, not a per-file one: the group is rebuilt once, after the files are
 * handled, because a rebuild reads the folders and a rebuild per file would read them once
 * per file.
 */
internal interface IndexGroupRebuilder {
    /** Rebuilds the group and says in one line what it did, or why it did not. */
    suspend fun rebuild(groupId: String): ReindexOutcome
}

/**
 * Why a run could not do its work at all.
 *
 * The detail is a system message or words already made in the language that is on; the
 * sentence around it belongs to the screen.
 */
internal data class RunProblem(val kind: Kind, val detail: String) {
    enum class Kind { FOLDERS_UNREADABLE, STOPPED_ABOVE }
}

/** What a notification about a run says, as facts. */
internal data class SummaryFacts(
    val ruleName: String,
    val matched: Int,
    val done: Int,
    val refused: Int,
    val stopped: Boolean,
    /** How many files the rule wants deleted and is waiting for him to approve. */
    val waiting: Int = 0,
)

/** What a rebuild did, in the words the run's record shows. */
internal data class ReindexOutcome(val ok: Boolean, val line: String)

/** One change a run made, or one it refused to make. */
internal data class RunChange(
    val path: String,
    val action: String,
    val outcome: RunOutcome,
    val ok: Boolean,
    /** What this change was, for the history, or null when it is not recorded. */
    val kind: LoggedOperationKind? = null,
    val originalName: String? = null,
    val newName: String? = null,
    val destination: String? = null,
    /** The file as the run first saw it, which a rename does not change. */
    val filePath: String = "",
    /** The bin item this delete left behind, when the bin took it. */
    val binId: String? = null,
)

internal data class RunResult(
    val changes: List<RunChange> = emptyList(),
    val looked: Int = 0,
    val truncated: Boolean = false,
    /** Folders the run was not allowed to look inside. */
    val unreadable: List<String> = emptyList(),
    /** Whether the run was stopped before it reached the end of the matches. */
    val stopped: Boolean = false,
    val problem: RunProblem? = null,
    val history: List<LoggedOperation> = emptyList(),
) {
    val changed: Int get() = changes.count { it.ok && it.outcome !is RunOutcome.WaitingForApproval }
    val refused: Int get() = changes.count { !it.ok }

    /** Files the rule wants deleted, now waiting in the queue for him to decide. */
    val waiting: Int get() = changes.count { it.outcome is RunOutcome.WaitingForApproval }
}

/** The history entry, or entries, a finished run leaves behind. */
internal fun historyOf(rule: AutomationRule, changes: List<RunChange>, atMillis: Long): List<LoggedOperation> {
    val done = changes.filter { it.ok }
    val entries = mutableListOf<LoggedOperation>()

    done.filter { it.kind == LoggedOperationKind.COPY }
        .groupBy { it.destination.orEmpty() }
        .forEach { (destination, copies) ->
            entries += LoggedOperation(
                id = java.util.UUID.randomUUID().toString(),
                kind = LoggedOperationKind.COPY,
                atMillis = atMillis,
                destinationParentId = destination,
                entries = copies.map { LoggedEntry(fileId = it.path, name = it.newName.orEmpty()) },
            )
        }

    done.filter { it.kind == LoggedOperationKind.ZIP }
        .groupBy { it.destination.orEmpty() }
        .forEach { (destination, zips) ->
            entries += LoggedOperation(
                id = java.util.UUID.randomUUID().toString(),
                kind = LoggedOperationKind.ZIP,
                atMillis = atMillis,
                destinationParentId = destination,
                entries = zips.map { zip ->
                    LoggedEntry(fileId = zip.path, name = zip.newName.orEmpty())
                },
            )
        }

    done.filter { it.kind == LoggedOperationKind.MOVE }
        .groupBy { it.destination.orEmpty() }
        .forEach { (destination, moves) ->
            entries += LoggedOperation(
                id = java.util.UUID.randomUUID().toString(),
                kind = LoggedOperationKind.MOVE,
                atMillis = atMillis,
                destinationParentId = destination,
                entries = moves.map { move ->
                    LoggedEntry(
                        fileId = move.path,
                        name = move.newName.orEmpty(),
                        originalParentId = move.filePath.substringBeforeLast('/'),
                        originalName = move.originalName,
                    )
                },
            )
        }

    val renames = done.filter { it.kind == LoggedOperationKind.RENAME }
    if (renames.isNotEmpty()) {
        entries += LoggedOperation(
            id = java.util.UUID.randomUUID().toString(),
            kind = LoggedOperationKind.RENAME,
            atMillis = atMillis,
            entries = renames.map {
                LoggedEntry(
                    fileId = it.path,
                    name = it.newName.orEmpty(),
                    originalName = it.originalName,
                )
            },
        )
    }

    val removed = done.filter { it.kind == LoggedOperationKind.DELETE }
    if (removed.isNotEmpty()) {
        val toBin = removed.count { it.action == ActionIds.MOVE_TO_BIN }
        entries += LoggedOperation(
            id = java.util.UUID.randomUUID().toString(),
            kind = LoggedOperationKind.DELETE,
            atMillis = atMillis,
            entries = removed.map { change ->
                LoggedEntry(
                    // Only a bin delete has something to point at: the bin item is the
                    // file, and the folder it came from is where it goes back.
                    fileId = change.binId,
                    name = change.path.substringAfterLast('/'),
                    originalParentId = change.filePath.substringBeforeLast('/', ""),
                )
            },
        )
    }

    return entries
}

/**
 * Doing what a rule says, once, when he presses Run.
 *
 * Every action is the action he added, in the order he added it, and nothing else
 * happens to a file. A guard refuses and says why: the copy loop guard and the
 * copy-once memory both stop a copy, and neither ever turns into a delete.
 *
 * A file that fails does not stop the run: the run goes on to the next file and
 * the result lists what happened to each, because stopping halfway would leave a
 * folder in a state nobody described.
 */
internal class AutomationRunner(
    private val copyMemory: CopyMemoryStore,
    private val keeper: BinKeeper? = null,
    private val notify: (String, String, String?) -> Unit = { _, _, _ -> },
    /** Where the run is written down, or null when nothing keeps a record. */
    private val recorder: RunRecorder? = null,
    /** The app's tags, favourites and collections, or null where there are none. */
    private val catalog: CatalogActions? = null,
    /** Asked between files, so a run can be stopped without leaving a folder half done. */
    private val shouldStop: () -> Boolean = { false },
    /** How many times a copy that failed for a moment is tried again. */
    private val retry: RetryPolicy = RetryPolicy.DEFAULT,
    /** Rebuilds an index group, or null where this run cannot reach one. */
    private val reindex: IndexGroupRebuilder? = null,
    /**
     * The words for what happened, for the report file the run writes.
     *
     * A run has no language of its own, and this class has no Context so it can be tested
     * without Android: the app hands in the same words the runs screen uses, so the report
     * file and the screen say the same thing in the same language.
     */
    private val outcomeWords: (RunOutcome) -> String = { it.toString() },
    /** The line a notification says when the rule did not give one of its own. */
    private val summaryWords: (SummaryFacts) -> String = { it.toString() },
    /**
     * Where a delete goes to be approved, or null where there is nowhere to put one.
     *
     * A rule never deletes on its own any more. Without a queue the run refuses rather than
     * deleting, so a caller that forgot to wire one cannot lose a file.
     */
    private val queue: DeleteQueueSink? = null,
    /**
     * The limits an archive is unpacked under by a rule.
     *
     * A run has no screen to ask on, so the limits it unpacks under have to be the app's own
     * and not a default picked in passing: this is where the app hands them in, and the
     * default keeps a test that does not care about archives working.
     */
    private val archiveLimits: ArchiveLimits = ArchiveLimits(),
    /** The sentence for an archive that was refused, in the language that is on. */
    private val archiveWords: (com.engemaa.fileflow.core.archive.ArchiveProblem, Long?) -> String =
        { problem, _ -> problem.name },
    /** Why the rule wants this file deleted, in the words the queue shows. */
    private val deleteReason: (AutomationRule, AutomationFile) -> String = { _, _ -> "" },
) {

    suspend fun run(rule: AutomationRule): RunResult = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val run = AutomationRun(
            id = java.util.UUID.randomUUID().toString(),
            ruleId = rule.id,
            ruleName = rule.name,
            ruleSchemaVersion = rule.schemaVersion,
            startedAt = startedAt,
        )
        recorder?.started(run)

        val scan = try {
            AutomationScan.collect(rule, FileFolderSource())
        } catch (error: Exception) {
            // The run happened and failed, so it is written down as a failure rather
            // than leaving a record that says it is still going.
            recorder?.finished(
                run.copy(
                    finishedAt = System.currentTimeMillis(),
                    state = RunState.FAILED,
                ),
            )
            return@withContext RunResult(
                problem = RunProblem(
                    RunProblem.Kind.FOLDERS_UNREADABLE,
                    error.message.orEmpty(),
                ),
            )
        }
        val now = Instant.now()
        // A contents condition costs a read per file, so it is worked out only for the
        // files the rest of the rule already lets through.
        val files = AutomationHashes.fill(rule, scan.files, now, ::contentHashOf)
        // Which files this run acts on is decided once, by the planner, so a preview shown
        // before the run and the run itself cannot disagree about it. The plan is the same
        // object the preview screen draws and the delete queue reads.
        val plan = AutomationPlanner.plan(
            rule = rule,
            files = files,
            now = now,
            // The run's plan is not cut short by the preview's own limit: the scan has
            // already bounded what it looked at, and cutting the plan again here would have
            // the run quietly do less than the rule says. The preview asks for the smaller
            // number because a screen shows what fits.
            limit = ScanLimits.DEFAULT_MAX_FILES,
        )
        val matched = plan.steps.map { it.file }.distinctBy { it.id }

        // A count far above what he expected is the sign of a rule about to touch the
        // wrong thing, and a rule that runs on its own has nobody to ask. The stop is
        // here, before the first action, so a stopped run has changed nothing at all.
        if (rule.stopAbove > 0 && matched.size > rule.stopAbove) {
            val outcome = RunOutcome.StoppedAbove(matched.size, rule.stopAbove)
            val change = RunChange(
                path = "",
                action = "Stop above " + rule.stopAbove,
                outcome = outcome,
                ok = false,
            )
            val items = listOf(
                RunItem(path = "", action = change.action, outcome = outcome, ok = false),
            )
            recorder?.finished(
                run.copy(
                    finishedAt = System.currentTimeMillis(),
                    state = RunState.NEEDS_REVIEW,
                    looked = scan.files.size,
                    items = items,
                ),
            )
            return@withContext RunResult(
                changes = listOf(change),
                looked = scan.files.size,
                truncated = scan.truncated,
                unreadable = scan.unreadable,
                problem = RunProblem(
                    RunProblem.Kind.STOPPED_ABOVE,
                    summaryWords(SummaryFacts(rule.name, matched.size, 0, 0, true)),
                ),
            )
        }

        // The memory as it stood when the run began: two copy actions in one rule
        // are both meant to happen, so the run does not refuse its own second copy.
        val memory = copyMemory.memory()
        val copied = mutableListOf<String>()
        val changes = mutableListOf<RunChange>()
        var index = 0

        var stopped = false
        for (entry in matched) {
            // Stopping is checked between files, never in the middle of one: half a
            // copy is worse than a file that was not reached.
            if (shouldStop()) {
                stopped = true
                break
            }
            index++
            val file = File(entry.id)
            // The copies this file got in this run, so a delete can check one landed
            // before the original goes.
            val copies = mutableListOf<File>()
            rule.actions.forEach { action ->
                val (change, copiedHash) = apply(action, file, entry, rule, index, memory, copies)
                if (change != null) {
                    changes += change
                    // Only a copy that actually happened is remembered. A refused
                    // one must be tried again next run, not written off as done.
                    if (change.ok && copiedHash != null) copied += copiedHash
                }
            }
        }

        if (copied.isNotEmpty()) {
            var updated = memory
            copied.forEach { hash -> updated = updated.record(rule.id, hash) }
            copyMemory.saveMemory(updated)
        }

        if (rule.actions.any { it.id == ActionIds.NOTIFY }) {
            val spec = rule.actions.first { it.id == ActionIds.NOTIFY }
            notify(
                spec.value(ActionIds.TITLE).ifBlank { rule.name },
                spec.value(ActionIds.MESSAGE).ifBlank {
                    // The numbers he asked for, in the order the plan shows them, and the
                    // rule's name so two rules' notifications are not identical. The words
                    // are the app's, in the language that is on.
                    summaryWords(
                        SummaryFacts(
                            ruleName = rule.name,
                            matched = matched.size,
                            done = changes.count {
                                it.ok && it.outcome !is RunOutcome.WaitingForApproval
                            },
                            refused = changes.count { !it.ok },
                            stopped = stopped,
                            waiting = changes.count {
                                it.outcome is RunOutcome.WaitingForApproval
                            },
                        ),
                    )
                },
                run.id,
            )
        }

        rule.actions.filter { it.id == ActionIds.REPORT }.forEach { action ->
            changes += writeReport(action, rule, changes.toList(), scan.files.size, scan.truncated)
        }

        // Rebuilding a group happens once, after the files are handled, and it runs no
        // rule: the walk it makes is the action's own, not one he started, so the "after a
        // scan" trigger stays quiet and a rule cannot set itself off in a loop.
        rule.actions.filter { it.id == ActionIds.REINDEX_GROUP }.forEach { action ->
            val groupId = action.value(ActionIds.INDEX_GROUP)
            val rebuilt: Pair<RunOutcome, Boolean> = when {
                reindex == null -> RunOutcome.Refused(RefusalReason.ReindexUnavailable) to false
                groupId.isBlank() -> RunOutcome.Refused(RefusalReason.NoIndexGroupChosen) to false
                else -> {
                    val outcome = reindex.rebuild(groupId)
                    // The rebuild reports its own line, already in the language that is on.
                    (if (outcome.ok) {
                        RunOutcome.Said(outcome.line)
                    } else {
                        RunOutcome.Refused(RefusalReason.ReindexFailed(outcome.line))
                    }) to outcome.ok
                }
            }
            changes += RunChange(
                path = groupId,
                // The id, not the words: the run's record outlives one language, and the
                // screen says what the action was called when it is read.
                action = ActionIds.REINDEX_GROUP,
                outcome = rebuilt.first,
                ok = rebuilt.second,
            )
        }

        val items = changes.map { change ->
            RunItem(
                path = change.filePath.ifEmpty { change.path },
                action = change.action,
                outcome = change.outcome,
                ok = change.ok,
            )
        }
        recorder?.finished(
            run.copy(
                finishedAt = System.currentTimeMillis(),
                state = if (stopped) {
                    RunState.CANCELLED
                } else {
                    AutomationRuns.stateOf(
                        matched = matched.size,
                        items = items,
                        unreadable = scan.unreadable,
                        watched = rule.folders.size,
                    )
                },
                looked = scan.files.size,
                unreadable = scan.unreadable,
                items = items,
            ),
        )

        RunResult(
            changes = changes,
            looked = scan.files.size,
            truncated = scan.truncated,
            unreadable = scan.unreadable,
            stopped = stopped,
            history = historyOf(rule, changes, System.currentTimeMillis()),
        )
    }

    private fun apply(
        action: AutomationAction,
        file: File,
        entry: AutomationFile,
        rule: AutomationRule,
        index: Int,
        memory: CopyMemory,
        copies: MutableList<File> = mutableListOf(),
    ): Pair<RunChange?, String?> = when (action.id) {
        ActionIds.MOVE_TO_BIN -> toBin(file, entry, action) to null
        ActionIds.DELETE -> queueForApproval(entry, rule, action) to null
        ActionIds.RENAME -> rename(file, action, index) to null
        ActionIds.COPY_TO -> copy(file, rule, action, memory, copies)
        ActionIds.MOVE_TO -> move(file, rule, action) to null
        ActionIds.ADD_TAG -> tag(entry, action) to null
        ActionIds.ADD_TO_FAVOURITES -> favourite(entry, action) to null
        ActionIds.ADD_TO_COLLECTION -> collect(entry, action) to null
        ActionIds.COMPRESS -> compress(file, action) to null
        ActionIds.EXTRACT -> extract(file, action) to null
        else -> null to null
    }

    private fun toBin(file: File, entry: AutomationFile, action: AutomationAction): RunChange {
        val keeper = this.keeper
            ?: return refused(entry, action, RefusalReason.BinUnavailable)
        val outcome = keeper.keep(
            name = file.name,
            originalFolderId = entry.folderPath,
            originalPath = entry.id,
            kind = BinKind.FILE,
            originalBytes = file.length(),
            trigger = BinTrigger.DELETE,
        ) { output -> file.inputStream().use { it.copyTo(output) } }
        return when (outcome) {
            is BinOutcome.Kept -> if (file.delete()) {
                done(entry, action, RunOutcome.InBin).copy(
                    kind = LoggedOperationKind.DELETE,
                    binId = outcome.item.id,
                )
            } else {
                refused(entry, action, RefusalReason.BinCopyKeptFileStays)
            }
            BinOutcome.NotKept -> refused(
                entry,
                action,
                RefusalReason.BinSwitchedOff,
            )
        }
    }

    /**
     * Putting a file in the delete queue instead of deleting it.
     *
     * He settled this: a rule may say "delete", and what it gets is a file waiting for him in
     * the bin, with the rule and the condition that caught it written next to it. The file is
     * not touched here at all, so the one action that could not be undone no longer happens
     * without him.
     */
    private fun queueForApproval(
        entry: AutomationFile,
        rule: AutomationRule,
        action: AutomationAction,
    ): RunChange {
        val sink = queue
            ?: return refused(entry, action, RefusalReason.DeleteNeedsApproval)
        sink.add(
            QueuedForDeletion(
                id = rule.id + "\u0000" + entry.id,
                ruleId = rule.id,
                ruleName = rule.name,
                reason = deleteReason(rule, entry),
                file = entry,
                queuedAt = System.currentTimeMillis(),
            ),
        )
        return done(entry, action, RunOutcome.WaitingForApproval)
    }

    private fun rename(file: File, action: AutomationAction, index: Int): RunChange {
        val entry = file.toAutomationFile()
        val pattern = action.value(ActionIds.PATTERN)
        val base = FileNames.baseName(file.name, false)
        val extension = FileNames.extensionOf(file.name, false)
        val replaced = pattern
            .replace("{name}", base)
            .replace("{ext}", extension)
            .replace("{n}", index.toString())
            .trim()
        val newName = when {
            replaced.isEmpty() -> return refused(entry, action, RefusalReason.PatternLeftNameEmpty)
            extension.isEmpty() || replaced.endsWith("." + extension) -> replaced
            else -> replaced + "." + extension
        }
        if (!FileNames.isValid(newName)) return refused(entry, action, RefusalReason.NameNotUsable)
        val target = File(file.parentFile, newName)
        if (target.exists()) return refused(entry, action, RefusalReason.NameTaken)
        return if (file.renameTo(target)) {
            RunChange(
                path = entry.folderPath + "/" + newName,
                action = action.id,
                outcome = RunOutcome.Renamed(newName),
                ok = true,
                filePath = entry.folderPath + "/" + file.name,
                kind = LoggedOperationKind.RENAME,
                originalName = file.name,
                newName = newName,
            )
        } else {
            refused(entry, action, RefusalReason.RenameFailed)
        }
    }

    /**
     * The file leaves where it is.
     *
     * A name already taken in the destination is a refusal, never a replacement:
     * quietly writing over a file is the one outcome he could not see coming. A
     * move across storage cannot be a rename, so it is a copy, a check that the
     * copy is the right size, and only then the removal of the original.
     */
    private fun move(file: File, rule: AutomationRule, action: AutomationAction): RunChange {
        val entry = file.toAutomationFile()
        val source = entry.folderPath + "/" + entry.name
        val destination = AutomationMatcher.normalise(
            dated(action.value(ActionIds.DESTINATION), file),
        )
        if (!destination.startsWith("/")) {
            return refused(entry, action, RefusalReason.MoveNeedsFullPath)
        }
        if (destination == AutomationMatcher.normalise(entry.folderPath)) {
            return refused(entry, action, RefusalReason.AlreadyInThatFolder)
        }
        val folder = File(destination)
        if (!folder.isDirectory && !folder.mkdirs()) {
            return refused(entry, action, RefusalReason.DestinationNotMade)
        }
        val taken = File(folder, file.name)
        val target = if (!taken.exists()) {
            taken
        } else if (rule.onNameTaken == OnNameTaken.RENAME_INCOMING) {
            freeName(folder, file.name)
        } else {
            return refused(entry, action, RefusalReason.NameTaken)
        }
        if (file.renameTo(target)) {
            return moved(entry, action, target)
        }
        // Different storage: copy, check the copy, and only then remove the original.
        return try {
            file.copyTo(target, overwrite = false)
            if (target.length() != file.length()) {
                target.delete()
                return refused(entry, action, RefusalReason.CopySizeDiffers(target.absolutePath))
            }
            if (!file.delete()) {
                return refused(
                    entry,
                    action,
                    RefusalReason.CopyKeptOriginalStays,
                )
            }
            moved(entry, action, target)
        } catch (error: Exception) {
            refused(entry, action, RefusalReason.MoveFailed(error.message.orEmpty()))
        }
    }

    /**
     * One ZIP per file, in the folder he picks.
     *
     * One archive per file rather than one archive per run, because a run records
     * what happened to each file: a single archive would leave nineteen files with
     * no result of their own. The file itself is left where it is, so this is the
     * one action here that adds something without moving anything.
     */
    private fun compress(file: File, action: AutomationAction): RunChange {
        val entry = file.toAutomationFile()
        val folder = File(AutomationMatcher.normalise(action.value(ActionIds.FOLDER)))
        if (!folder.isDirectory && !folder.mkdirs()) {
            return refused(entry, action, RefusalReason.ZipFolderNotMade)
        }
        val base = FileNames.baseName(file.name, false).ifBlank { file.name }
        val target = freeName(folder, base + ".zip")
        return try {
            target.outputStream().use { output ->
                ZipCreator().create(
                    output,
                    listOf(
                        object : ZipSource {
                            override val path: String = file.name
                            override fun open() = file.inputStream()
                        },
                    ),
                )
            }
            RunChange(
                path = target.absolutePath,
                action = action.id,
                outcome = RunOutcome.Compressed(target.absolutePath),
                ok = true,
                kind = LoggedOperationKind.ZIP,
                newName = target.name,
                destination = folder.absolutePath,
                filePath = entry.folderPath + "/" + entry.name,
            )
        } catch (error: Exception) {
            target.delete()
            refused(entry, action, RefusalReason.ZipFailed(error.message.orEmpty()))
        }
    }

    /**
     * A ZIP becomes a folder of what it holds, in the folder he picks.
     *
     * The archive stays where it is: extracting adds files, it does not move the
     * archive, and the entry paths inside are checked by the extractor before
     * anything is written, so an archive cannot write outside the folder it was
     * told to unpack into.
     */
    private fun extract(file: File, action: AutomationAction): RunChange {
        val entry = file.toAutomationFile()
        val into = File(AutomationMatcher.normalise(action.value(ActionIds.FOLDER)))
        if (!into.isDirectory && !into.mkdirs()) {
            return refused(entry, action, RefusalReason.UnpackFolderNotMade)
        }
        val base = FileNames.baseName(file.name, false).ifBlank { "unpacked" }
        val folder = freeName(into, base)
        if (!folder.mkdirs()) {
            return refused(entry, action, RefusalReason.ArchiveFolderNotMade)
        }
        return try {
            val report = file.inputStream().use { input ->
                ZipExtractor(archiveLimits).extract(input, FolderZipSink(folder))
            }
            val done = report.extracted.size
            if (done == 0) {
                folder.deleteRecursively()
                refused(entry, action, RefusalReason.ArchiveHeldNothing)
            } else {
                RunChange(
                    path = folder.absolutePath,
                    action = action.id,
                    outcome = RunOutcome.Unpacked(
                        files = done,
                        into = folder.absolutePath,
                        failed = report.failed.size,
                    ),
                    ok = true,
                    kind = LoggedOperationKind.CREATE,
                    newName = folder.name,
                    destination = into.absolutePath,
                    filePath = entry.folderPath + "/" + entry.name,
                )
            }
        } catch (stopped: ArchiveException) {
            // A refused archive is not a broken one: a bomb, or more than the app unpacks at
            // once, has its own sentence, and the folder it made is taken back.
            folder.deleteRecursively()
            refused(
                entry,
                action,
                RefusalReason.UnpackFailed(archiveWords(stopped.problem, stopped.limit)),
            )
        } catch (error: Exception) {
            folder.deleteRecursively()
            refused(entry, action, RefusalReason.UnpackFailed(error.message.orEmpty()))
        }
    }

    private fun tag(entry: AutomationFile, action: AutomationAction): RunChange {
        val name = action.value(ActionIds.TAG).trim()
        if (name.isEmpty()) return refused(entry, action, RefusalReason.TagNoName)
        val catalog = catalog
            ?: return refused(entry, action, RefusalReason.TagsUnreachable)
        val added = catalog.addTag(entry.folderPath + "/" + entry.name, name)
        return if (added) {
            done(entry, action, RunOutcome.Tagged(name))
        } else {
            refused(entry, action, RefusalReason.TagNotAdded)
        }
    }

    private fun favourite(entry: AutomationFile, action: AutomationAction): RunChange {
        val catalog = catalog
            ?: return refused(entry, action, RefusalReason.FavouritesUnreachable)
        val added = catalog.addToFavourites(entry.folderPath + "/" + entry.name)
        return if (added) {
            done(entry, action, RunOutcome.InFavourites)
        } else {
            refused(entry, action, RefusalReason.FavouriteNotAdded)
        }
    }

    private fun collect(entry: AutomationFile, action: AutomationAction): RunChange {
        val name = action.value(ActionIds.COLLECTION).trim()
        if (name.isEmpty()) return refused(entry, action, RefusalReason.CollectionNoName)
        val catalog = catalog
            ?: return refused(entry, action, RefusalReason.CollectionsUnreachable)
        val added = catalog.addToCollection(entry.folderPath + "/" + entry.name, name)
        return if (added) {
            done(entry, action, RunOutcome.InCollection(name))
        } else {
            refused(entry, action, RefusalReason.CollectionNotAdded)
        }
    }

    /**
     * A destination with the date in it, filled in from the file's own date.
     *
     * "Pictures/{year}/{month}" is how a rule sorts by date, and the date it uses is
     * the file's, not today's: a photo taken in March belongs in March even when the
     * rule runs in December.
     */
    private fun dated(destination: String, file: File): String =
        AutomationPaths.dated(destination, file.lastModified())

    private fun moved(entry: AutomationFile, action: AutomationAction, target: File) = RunChange(
        path = target.absolutePath,
        action = action.id,
        outcome = RunOutcome.Moved(target.absolutePath),
        ok = true,
        kind = LoggedOperationKind.MOVE,
        originalName = entry.name,
        newName = target.name,
        destination = target.parentFile?.absolutePath,
        filePath = entry.folderPath + "/" + entry.name,
    )

    private fun copy(
        file: File,
        rule: AutomationRule,
        action: AutomationAction,
        memory: CopyMemory,
        copies: MutableList<File> = mutableListOf(),
    ): Pair<RunChange, String?> {
        val entry = file.toAutomationFile()
        val destination = dated(action.value(ActionIds.DESTINATION), file)
        AutomationCopyGuard.problem(rule, destination)?.let { problem ->
            // A run has no words of its own: it records what happened, and the sentence it
            // writes is the one the result shows. The loop case names the folder, because
            // that is the part he has to change.
            val outcome = (problem as? RuleProblem.CopyIntoWatchedFolder)?.folder
                ?.let { folder -> RefusalReason.WouldCopyIntoWatched(folder) }
                ?: RefusalReason.CopyNoDestination
            return refused(entry, action, outcome) to null
        }
        val hash = if (file.isFile) hashOf(file) else null
        if (AutomationCopyGuard.alreadyCopied(rule, hash, memory)) {
            return refused(entry, action, RefusalReason.AlreadyCopiedOnce) to null
        }
        val folder = File(destination)
        if (!folder.isDirectory && !folder.mkdirs()) {
            return refused(entry, action, RefusalReason.DestinationNotMade) to null
        }
        val target = freeName(folder, file.name)
        // A copy can fail because the storage was busy for a moment, which is worth
        // one more try; a half-written target is removed first, because appending to
        // it would be worse than not copying at all.
        val attempt = retry.attempt(
            block = {
                runCatching {
                    file.copyTo(target, overwrite = false)
                    target.length() == file.length()
                }.getOrDefault(false)
            },
            succeeded = { copied -> copied },
            beforeRetry = { target.delete() },
        )
        if (attempt.result) {
            copies += target
            return done(
                entry,
                action,
                RunOutcome.Copied(target.absolutePath, attempt.attempts),
            ).copy(
                kind = LoggedOperationKind.COPY,
                newName = target.name,
                destination = folder.absolutePath,
            ) to hash
        }
        target.delete()
        return refused(
            entry,
            action,
            RefusalReason.CopyFailed(attempt.attempts),
        ) to null
    }


    /** A name in [folder] that is free, in the "(1)" style a file manager uses. */
    private fun freeName(folder: File, name: String): File {
        var candidate = File(folder, name)
        if (!candidate.exists()) return candidate
        val base = FileNames.baseName(name, false)
        val extension = FileNames.extensionOf(name, false)
        var counter = 1
        while (candidate.exists() && counter < 1000) {
            val suffix = " (" + counter + ")"
            val newName = if (extension.isEmpty()) base + suffix else base + suffix + "." + extension
            candidate = File(folder, newName)
            counter++
        }
        return candidate
    }

    private fun writeReport(
        action: AutomationAction,
        rule: AutomationRule,
        changes: List<RunChange>,
        looked: Int,
        truncated: Boolean,
    ): RunChange {
        val folder = File(action.value(ActionIds.FOLDER))
        val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .format(Instant.now().atZone(ZoneId.systemDefault()))
        val name = action.value(ActionIds.NAME)
            .replace("{date}", DateTimeFormatter.ofPattern("yyyy-MM-dd").format(java.time.LocalDate.now()))
            .ifBlank { "automation-report.txt" }
        if (!folder.isDirectory && !folder.mkdirs()) {
            return RunChange(folder.absolutePath, action.id, RunOutcome.Refused(RefusalReason.ReportFolderNotMade), false)
        }
        val target = freeName(folder, name)
        val text = buildString {
            appendLine("Automation: " + rule.name)
            appendLine("Run at " + stamp)
            appendLine("Looked at " + looked + " files" + if (truncated) " (the walk stopped at its limit)" else "")
            appendLine()
            changes.forEach { change ->
                appendLine((if (change.ok) "done    " else "refused ") + change.action + "  " + change.path)
                appendLine("        " + outcomeWords(change.outcome))
            }
        }
        return try {
            target.writeText(text)
            RunChange(target.absolutePath, action.id, RunOutcome.ReportWritten, true)
        } catch (error: Exception) {
            RunChange(target.absolutePath, action.id, RunOutcome.Refused(RefusalReason.ReportNotWritten), false)
        }
    }

    private fun done(entry: AutomationFile, action: AutomationAction, outcome: RunOutcome) =
        RunChange(
            path = entry.folderPath + "/" + entry.name,
            action = action.id,
            outcome = outcome,
            ok = true,
            filePath = entry.folderPath + "/" + entry.name,
        )

    private fun refused(entry: AutomationFile, action: AutomationAction, reason: RefusalReason) =
        refused(entry, action, RunOutcome.Refused(reason))

    private fun refused(entry: AutomationFile, action: AutomationAction, outcome: RunOutcome) =
        RunChange(
            path = entry.folderPath + "/" + entry.name,
            action = action.id,
            outcome = outcome,
            ok = false,
            filePath = entry.folderPath + "/" + entry.name,
        )

    private fun hashOf(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun File.toAutomationFile(): AutomationFile = AutomationFile(
        id = absolutePath,
        name = name,
        folderPath = parentFile?.absolutePath.orEmpty(),
        isDirectory = isDirectory,
        size = if (isDirectory) 0L else length(),
        modifiedAt = lastModified().takeIf { it > 0L },
    )
}

/**
 * Where an extracted archive is written: a plain folder on the device.
 *
 * The extractor checks every entry path before it calls this, so nothing here has
 * to decide whether a path is safe; it only has to write where it is told.
 */
private class FolderZipSink(private val root: File) : ZipSink {

    private companion object {
        /** The ending a staged entry carries until it is whole, as the provider sink uses. */
        const val STAGED_SUFFIX = ".catfe-part"
    }

    override fun createDirectory(path: String) {
        File(root, path).mkdirs()
    }

    /**
     * Writes under a temporary name beside the real one, so a cancelled run, a refused
     * archive or a killed app leaves a `.catfe-part` file rather than half a file wearing
     * the name of a complete one.
     */
    override fun openEntry(path: String): java.io.OutputStream {
        val target = staged(path)
        target.parentFile?.mkdirs()
        return target.outputStream()
    }

    override fun commitEntry(path: String) {
        val staged = staged(path)
        if (!staged.isFile) return
        val target = File(root, path)
        // Extraction replaces what is already there, and a rename onto an existing name is
        // refused on some file systems rather than replacing it.
        if (target.exists()) target.delete()
        staged.renameTo(target)
    }

    override fun discardEntry(path: String) {
        staged(path).delete()
    }

    private fun staged(path: String): File = File(root, path + STAGED_SUFFIX)
}

/** Null when every copy of [file] holds the same bytes, or a reason it does not. */
internal fun copiesProblem(file: File, copies: List<File>): RefusalReason? {
    if (copies.isEmpty()) return null
    val sourceHash = sha256OfFile(file)
        ?: return RefusalReason.OriginalUnreadable
    copies.forEach { copy ->
        if (!copy.isFile) return RefusalReason.CopyMissing(copy.absolutePath)
        if (copy.length() != file.length()) {
            return RefusalReason.CopyDifferentSize(copy.absolutePath)
        }
        val copyHash = sha256OfFile(copy)
        if (copyHash != sourceHash) {
            return RefusalReason.CopyDifferentBytes(copy.absolutePath)
        }
    }
    return null
}
