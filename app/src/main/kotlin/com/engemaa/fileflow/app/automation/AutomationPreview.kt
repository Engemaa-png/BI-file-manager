package com.engemaa.fileflow.app.automation

import com.engemaa.fileflow.core.automation.AutomationExplainer
import com.engemaa.fileflow.core.automation.MatchReason
import com.engemaa.fileflow.core.automation.ActionIds
import com.engemaa.fileflow.core.automation.AutomationFile
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationPaths
import com.engemaa.fileflow.core.automation.AutomationPlanner
import com.engemaa.fileflow.core.automation.AutomationScan
import com.engemaa.fileflow.core.automation.SetAside
import com.engemaa.fileflow.core.automation.FolderSource
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The real folders behind a rule, read as files. */
internal class FileFolderSource : FolderSource {

    override fun list(folder: String): List<AutomationFile> {
        val directory = File(folder)
        // Not a folder, or not allowed: both throw, because an empty answer would
        // read as "the folder holds nothing" and the rule would look like it worked.
        if (!directory.isDirectory) throw java.io.IOException("not a folder")
        if (!directory.canRead()) throw java.io.IOException("not allowed to read it")
        val listed = directory.listFiles()
            ?: throw java.io.IOException("the folder could not be listed")
        return listed.map { entry ->
            AutomationFile(
                id = entry.absolutePath,
                name = entry.name,
                folderPath = folder,
                isDirectory = entry.isDirectory,
                size = if (entry.isDirectory) 0L else entry.length(),
                modifiedAt = entry.lastModified().takeIf { it > 0L },
            )
        }
    }
}

/** What a rule would do right now, worked out without touching a single file. */
/**
 * Why a preview could not look.
 *
 * The detail is the system's own words, which no app can translate; the sentence around it
 * belongs to the screen, in the language that is on.
 */
internal data class PreviewProblem(val detail: String)

internal data class PreviewResult(
    val matched: List<AutomationFile> = emptyList(),
    /** Why each matched file matched, in the same order. */
    val reasons: List<MatchReason> = emptyList(),
    val looked: Int = 0,
    val truncated: Boolean = false,
    val problem: PreviewProblem? = null,
    /** Folders the preview was not allowed to look inside. */
    val unreadable: List<String> = emptyList(),
    /** Names the run would find already taken in the destination. */
    val conflicts: List<String> = emptyList(),
    /** What the files add up to, in bytes. */
    val bytes: Long = 0L,
    /** Files a group rule set aside, each with its reason. */
    val setAside: List<SetAside> = emptyList(),
)

/**
 * The preview.
 *
 * It walks and matches and stops there: nothing is moved, copied, renamed or
 * deleted, and no hash is recorded. This is the button that has to exist before a
 * rule with a delete in it is worth running, so it is deliberately the cheapest
 * thing to press.
 */
internal suspend fun previewRule(rule: AutomationRule): PreviewResult = withContext(Dispatchers.IO) {
    try {
        val (scan, matched) = AutomationScan.matching(rule, FileFolderSource(), hashOf = ::contentHashOf)
        // The preview groups exactly as the plan does, so a preview can never say five while
        // the run acts on two.
        val grouping = rule.grouping
        val kept: List<AutomationFile>
        val setAside: List<SetAside>
        if (grouping == null) {
            kept = matched
            setAside = emptyList()
        } else {
            val pair = AutomationPlanner.grouped(grouping, matched)
            kept = pair.first
            setAside = pair.second
        }
        val destinations = rule.actions
            .filter { it.id == ActionIds.MOVE_TO || it.id == ActionIds.COPY_TO }
            .map { it.value(ActionIds.DESTINATION) }
        // A name already taken in the destination is the one thing a person cannot see
        // from a list of matches, and it is exactly what a run would refuse.
        val conflicts = kept.flatMap { file ->
            destinations.mapNotNull { destination ->
                if (destination.isBlank()) return@mapNotNull null
                val folder = AutomationPaths.dated(destination, file.modifiedAt)
                val target = File(folder, file.name)
                if (target.exists()) folder + "/" + file.name else null
            }
        }.distinct()

        PreviewResult(
            matched = kept,
            reasons = kept.map { file -> AutomationExplainer.reason(rule, file) },
            conflicts = conflicts,
            bytes = kept.sumOf { it.size },
            setAside = setAside,
            looked = scan.files.size,
            truncated = scan.truncated,
            unreadable = scan.unreadable,
        )
    } catch (error: Exception) {
        PreviewResult(problem = PreviewProblem(error.message.orEmpty()))
    }
}

/**
 * What the builder says while he edits: how many files the rule would catch now.
 *
 * It is the same walk and the same matcher a run uses, so the number cannot disagree with
 * what pressing run would do. Null when the rule could not look at all, because a count of
 * zero from a folder nobody could read would be a lie he would act on.
 */
internal data class LiveCount(
    val files: Int,
    val truncated: Boolean,
    val unreadable: Int,
) {
    companion object {
        fun of(result: PreviewResult): LiveCount? = if (result.problem != null) {
            null
        } else {
            LiveCount(
                files = result.matched.size,
                truncated = result.truncated,
                unreadable = result.unreadable.size,
            )
        }
    }
}

/**
 * The same preview, over a set of files instead of the folders on the phone.
 *
 * It exists for the test data button: a rule can be tried on a fake folder that holds the cases
 * which decide the answer, without pointing it at anything of his. It goes through the same
 * matcher, the same grouping and the same planner, so what he learns from the fake set is true
 * of the real one.
 */
internal fun previewOver(
    rule: AutomationRule,
    files: List<AutomationFile>,
    now: java.time.Instant = java.time.Instant.now(),
): PreviewResult {
    val matched = com.engemaa.fileflow.core.automation.AutomationMatcher.matching(rule, files, now)
    val grouping = rule.grouping
    val kept: List<AutomationFile>
    val setAside: List<SetAside>
    if (grouping == null) {
        kept = matched
        setAside = emptyList()
    } else {
        val pair = AutomationPlanner.grouped(grouping, matched)
        kept = pair.first
        setAside = pair.second
    }
    val plan = AutomationPlanner.plan(rule, files, now)
    return PreviewResult(
        matched = kept,
        reasons = kept.map { file -> AutomationExplainer.reason(rule, file, now) },
        looked = files.size,
        truncated = plan.truncated,
        conflicts = plan.collisions,
        bytes = kept.sumOf { it.size },
        setAside = setAside,
    )
}
