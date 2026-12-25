package com.engemaa.fileflow.app.automation

import android.content.Context
import androidx.annotation.StringRes
import com.engemaa.fileflow.core.automation.ActionIds
import com.engemaa.fileflow.core.automation.ActionProblem
import com.engemaa.fileflow.core.automation.ActionRegistry
import com.engemaa.fileflow.core.automation.AutomationAction
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationRules
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.automation.AutomationTemplates
import com.engemaa.fileflow.core.automation.AgeUnit
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionSubject
import com.engemaa.fileflow.core.automation.ConditionVerdict
import com.engemaa.fileflow.core.automation.DeletionKind
import com.engemaa.fileflow.core.automation.MatchReason
import com.engemaa.fileflow.core.automation.NumberComparison
import com.engemaa.fileflow.core.automation.TextComparison
import com.engemaa.fileflow.core.automation.TimeComparison
import com.engemaa.fileflow.core.automation.HealthNote
import com.engemaa.fileflow.core.automation.RuleProblem
import com.engemaa.fileflow.core.model.Numbers
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.app.screens.describe
import com.engemaa.fileflow.core.automation.RunOutcome
import com.engemaa.fileflow.core.automation.RefusalReason
import com.engemaa.fileflow.core.automation.AutomationReports

/**
 * The words of an automation.
 *
 * core/automation names an action, a field and a problem by id or by a reason, because it
 * has no Android resources and does not know what language the phone is in. This is where
 * those ids become sentences, in English, Arabic or German. A new action is a new entry in
 * the two maps here; a new problem is a new line in [problem], and the `when` will not
 * compile until it is there, so no language can quietly fall back to English.
 *
 * The functions take a Context rather than being composables because a run writes its
 * report line in a coroutine, before anything is shown.
 */
internal object AutomationWords {

    /** The action's name, or null when this build does not ship that action. */
    @StringRes
    fun titleOrNull(actionId: String): Int? = when (actionId) {
        ActionIds.MOVE_TO_BIN -> R.string.automation_action_move_to_bin
        ActionIds.DELETE -> R.string.automation_action_delete
        ActionIds.RENAME -> R.string.automation_action_rename
        ActionIds.COPY_TO -> R.string.automation_action_copy_to
        ActionIds.MOVE_TO -> R.string.automation_action_move_to
        ActionIds.ADD_TAG -> R.string.automation_action_add_tag
        ActionIds.ADD_TO_FAVOURITES -> R.string.automation_action_add_to_favourites
        ActionIds.ADD_TO_COLLECTION -> R.string.automation_action_add_to_collection
        ActionIds.COMPRESS -> R.string.automation_action_compress
        ActionIds.EXTRACT -> R.string.automation_action_extract
        ActionIds.NOTIFY -> R.string.automation_action_notify
        ActionIds.REPORT -> R.string.automation_action_report
        ActionIds.REINDEX_GROUP -> R.string.automation_action_reindex_group
        else -> null
    }

    /** The action's name, with the line that says so when this build does not know it. */
    @StringRes
    fun titleOrUnknown(actionId: String): Int =
        titleOrNull(actionId) ?: R.string.automation_action_unknown

    fun titleOrNull(context: Context, actionId: String): String? =
        titleOrNull(actionId)?.let { context.getString(it) }

    fun title(context: Context, actionId: String): String =
        context.getString(titleOrUnknown(actionId))

    /** One line on what the action is for, or null when this build does not know it. */
    @StringRes
    fun summaryOrNull(actionId: String): Int? = when (actionId) {
        ActionIds.MOVE_TO_BIN -> R.string.automation_summary_move_to_bin
        ActionIds.DELETE -> R.string.automation_summary_delete
        ActionIds.RENAME -> R.string.automation_summary_rename
        ActionIds.COPY_TO -> R.string.automation_summary_copy_to
        ActionIds.MOVE_TO -> R.string.automation_summary_move_to
        ActionIds.ADD_TAG -> R.string.automation_summary_add_tag
        ActionIds.ADD_TO_FAVOURITES -> R.string.automation_summary_add_to_favourites
        ActionIds.ADD_TO_COLLECTION -> R.string.automation_summary_add_to_collection
        ActionIds.COMPRESS -> R.string.automation_summary_compress
        ActionIds.EXTRACT -> R.string.automation_summary_extract
        ActionIds.NOTIFY -> R.string.automation_summary_notify
        ActionIds.REPORT -> R.string.automation_summary_report
        ActionIds.REINDEX_GROUP -> R.string.automation_summary_reindex_group
        else -> null
    }

    /** One line on what the action is for, with a line that says so when it is not known. */
    @StringRes
    fun summaryOrUnknown(actionId: String): Int =
        summaryOrNull(actionId) ?: R.string.automation_action_unknown

    /** What one field of one action is called. */
    @StringRes
    fun fieldLabel(actionId: String, fieldKey: String): Int = when (actionId to fieldKey) {
        ActionIds.RENAME to ActionIds.PATTERN -> R.string.automation_field_rename_pattern
        ActionIds.COPY_TO to ActionIds.DESTINATION -> R.string.automation_field_copy_to_destination
        ActionIds.MOVE_TO to ActionIds.DESTINATION -> R.string.automation_field_move_to_destination
        ActionIds.ADD_TAG to ActionIds.TAG -> R.string.automation_field_add_tag_tag
        ActionIds.ADD_TO_COLLECTION to ActionIds.COLLECTION ->
            R.string.automation_field_add_to_collection_collection
        ActionIds.COMPRESS to ActionIds.FOLDER -> R.string.automation_field_compress_folder
        ActionIds.EXTRACT to ActionIds.FOLDER -> R.string.automation_field_extract_folder
        ActionIds.NOTIFY to ActionIds.TITLE -> R.string.automation_field_notify_title
        ActionIds.NOTIFY to ActionIds.MESSAGE -> R.string.automation_field_notify_message
        ActionIds.REPORT to ActionIds.FOLDER -> R.string.automation_field_report_folder
        ActionIds.REPORT to ActionIds.NAME -> R.string.automation_field_report_name
        ActionIds.REINDEX_GROUP to ActionIds.INDEX_GROUP ->
            R.string.automation_field_reindex_group_index_group
        else -> R.string.automation_field_unnamed
    }

    fun label(context: Context, actionId: String, fieldKey: String): String =
        context.getString(fieldLabel(actionId, fieldKey))

    /** The grey example a field shows while it is empty, or null when it shows none. */
    @StringRes
    fun placeholder(actionId: String, fieldKey: String): Int? = when (actionId to fieldKey) {
        ActionIds.RENAME to ActionIds.PATTERN -> R.string.automation_placeholder_rename_pattern
        ActionIds.COPY_TO to ActionIds.DESTINATION ->
            R.string.automation_placeholder_copy_to_destination
        ActionIds.MOVE_TO to ActionIds.DESTINATION ->
            R.string.automation_placeholder_move_to_destination
        ActionIds.ADD_TAG to ActionIds.TAG -> R.string.automation_placeholder_add_tag_tag
        ActionIds.ADD_TO_COLLECTION to ActionIds.COLLECTION ->
            R.string.automation_placeholder_add_to_collection_collection
        ActionIds.COMPRESS to ActionIds.FOLDER -> R.string.automation_placeholder_compress_folder
        ActionIds.EXTRACT to ActionIds.FOLDER -> R.string.automation_placeholder_extract_folder
        ActionIds.NOTIFY to ActionIds.TITLE -> R.string.automation_placeholder_notify_title
        ActionIds.NOTIFY to ActionIds.MESSAGE -> R.string.automation_placeholder_notify_message
        ActionIds.REPORT to ActionIds.FOLDER -> R.string.automation_placeholder_report_folder
        ActionIds.REPORT to ActionIds.NAME -> R.string.automation_placeholder_report_name
        else -> null
    }

    /**
     * A template's name, which is also the name of the rule it builds.
     *
     * The three ids are the only templates there are; the last line is a shape to copy when
     * a fourth is added, so the list cannot come out blank while its words are missing.
     */
    @StringRes
    fun templateName(templateId: String): Int = when (templateId) {
        "old-apks" -> R.string.automation_template_old_apks
        "screenshots" -> R.string.automation_template_screenshots
        "by-date" -> R.string.automation_template_by_date
        else -> R.string.automation_template_old_apks
    }

    @StringRes
    fun templateSummary(templateId: String): Int = when (templateId) {
        "old-apks" -> R.string.automation_template_old_apks_summary
        "screenshots" -> R.string.automation_template_screenshots_summary
        "by-date" -> R.string.automation_template_by_date_summary
        else -> R.string.automation_template_old_apks_summary
    }

    @StringRes
    fun categoryTitle(category: AutomationTemplates.Category): Int = when (category) {
        AutomationTemplates.Category.STORAGE -> R.string.automation_category_storage
        AutomationTemplates.Category.ORGANIZATION -> R.string.automation_category_organization
    }

    /**
     * One action with its values, for a list: "Move to a folder: /storage/...".
     *
     * The separator is a resource because Arabic writes the comma the other way round, and
     * the join happens here rather than inside a composable, where it would have to reach
     * for a resource in the middle of a string.
     */
    fun describe(context: Context, action: AutomationAction): String {
        val spec = ActionRegistry.specOf(action.id)
            ?: return context.getString(R.string.automation_action_unknown)
        val details = spec.fields.mapNotNull { field -> action.value(field.key).ifBlank { null } }
        val title = context.getString(titleOrUnknown(action.id))
        if (details.isEmpty()) return title
        return context.getString(
            R.string.automation_action_with_values,
            title,
            // The separator is the comma alone; the space after it is added here, so a
            // resource compiler that trims trailing space cannot glue two words together.
            details.joinToString(context.getString(R.string.automation_list_separator) + " "),
        )
    }

    /** Every reason the builder is holding a rule back, in the phone's language. */
    fun problems(context: Context, rule: AutomationRule): List<String> =
        AutomationRules.problems(rule).map { problem -> problem(context, problem) }

    /** One reason the builder is holding a rule back. */
    fun problem(context: Context, problem: RuleProblem): String = when (problem) {
        RuleProblem.NameBlank -> context.getString(R.string.automation_problem_name_blank)
        RuleProblem.NeedsDryRun -> context.getString(R.string.automation_problem_needs_dry_run)
        RuleProblem.NoFolders -> context.getString(R.string.automation_problem_no_folders)
        RuleProblem.BlankFolder -> context.getString(R.string.automation_problem_blank_folder)
        RuleProblem.NoBlocks -> context.getString(R.string.automation_problem_no_blocks)
        is RuleProblem.EmptyBlock -> context.getString(
            R.string.automation_problem_empty_block,
            problem.number,
        )

        is RuleProblem.ConditionNeedsValue -> context.getString(
            R.string.automation_problem_condition_value,
            context.getString(subject(problem.subject)),
        )

        RuleProblem.ConditionNotARegex -> context.getString(R.string.automation_problem_not_a_regex)
        RuleProblem.NegativeSize -> context.getString(R.string.automation_problem_negative_size)
        RuleProblem.NegativeDate -> context.getString(R.string.automation_problem_negative_date)
        RuleProblem.HashMissing -> context.getString(R.string.automation_problem_hash_missing)
        RuleProblem.HashNotSha256 -> context.getString(R.string.automation_problem_hash_not_sha256)
        RuleProblem.TriggerTimeImpossible ->
            context.getString(R.string.automation_problem_trigger_time)

        RuleProblem.TriggerTooFewHours ->
            context.getString(R.string.automation_problem_trigger_hours)

        is RuleProblem.TriggerTooLittleFreeSpace -> context.getString(
            R.string.automation_problem_trigger_space,
            Numbers.withUnit(problem.gigabytes.toString() + " GB"),
        )

        is RuleProblem.TriggerTooFewFiles -> context.resources.getQuantityString(
            R.plurals.automation_problem_trigger_files,
            problem.files,
            problem.files,
        )

        RuleProblem.NoActions -> context.getString(R.string.automation_problem_no_actions)
        is RuleProblem.BadAction -> actionProblem(context, problem.actionId, problem.problem)
        is RuleProblem.CopyIntoWatchedFolder ->
            context.getString(R.string.automation_problem_copy_loop, problem.folder)
    }

    /** What is wrong with one action, with its field named the way the builder names it. */
    fun actionProblem(
        context: Context,
        actionId: String,
        problem: ActionProblem,
    ): String = when (problem) {
        is ActionProblem.UnknownAction ->
            context.getString(R.string.automation_problem_unknown_action)

        is ActionProblem.FieldEmpty -> context.getString(
            R.string.automation_problem_field_empty,
            label(context, actionId, problem.fieldKey),
        )

        is ActionProblem.NotAFullPath -> context.getString(
            R.string.automation_problem_not_full_path,
            label(context, actionId, problem.fieldKey),
        )

        ActionProblem.PatternHasSlash ->
            context.getString(R.string.automation_problem_pattern_slash)
    }

    @StringRes
    private fun subject(subject: ConditionSubject): Int = when (subject) {
        ConditionSubject.NAME -> R.string.automation_subject_name
        ConditionSubject.TYPE -> R.string.automation_subject_type
        ConditionSubject.FOLDER -> R.string.automation_subject_folder
    }

    /**
     * One line for a rule in the list: when it runs, what it matches, what it does.
     *
     * The counts go through plural resources, because Arabic has a shape for one, for two
     * and for a handful that English and German do not have.
     */
    fun ruleSummary(context: Context, rule: AutomationRule): String {
        val conditions = rule.blocks.sumOf { it.conditions.size }
        val actions = rule.actions.size
        val folders = rule.folders.size
        return listOf(
            triggerSummary(context, rule.trigger),
            context.resources.getQuantityString(R.plurals.automation_conditions, conditions, conditions),
            context.resources.getQuantityString(R.plurals.automation_actions, actions, actions),
            context.resources.getQuantityString(R.plurals.automation_folders, folders, folders),
        ).joinToString(context.getString(R.string.automation_list_separator) + " ")
    }

    /** When a rule runs, as one line. */
    fun triggerSummary(context: Context, trigger: AutomationTrigger): String = when (trigger) {
        AutomationTrigger.OnDemand -> context.getString(R.string.automation_trigger_on_demand)
        AutomationTrigger.OnFolderChange -> context.getString(R.string.automation_trigger_change)
        AutomationTrigger.OnCharge -> context.getString(R.string.automation_trigger_charge)
        is AutomationTrigger.OnLowStorage -> context.getString(
            R.string.automation_trigger_low_storage,
            Numbers.withUnit(trigger.freeGigabytes.toString() + " GB"),
        )

        is AutomationTrigger.OnFileCount -> context.resources.getQuantityString(
            R.plurals.automation_trigger_file_count,
            trigger.files,
            trigger.files,
        )

        AutomationTrigger.AfterIndexScan -> context.getString(R.string.automation_trigger_scan)
        is AutomationTrigger.AtTime -> context.getString(
            R.string.automation_trigger_at_time,
            two(trigger.hour) + ":" + two(trigger.minute),
        )

        is AutomationTrigger.EveryHours -> context.resources.getQuantityString(
            R.plurals.automation_trigger_every_hours,
            trigger.hours,
            trigger.hours,
        )
    }

    /** A clock time as two digits, so 7:05 is not written 7:5. */
    private fun two(value: Int): String = value.toString().padStart(2, '0')

    /** One line about a rule that is worth a second look, in the phone's language. */
    fun health(context: Context, note: HealthNote): String = when (note) {
        is HealthNote.FailsItsOwnChecks -> context.getString(
            R.string.automation_health_checks,
            problem(context, note.problem),
        )

        HealthNote.NotRunYet -> context.getString(R.string.automation_health_not_run)
        is HealthNote.FoldersUnreadable -> context.resources.getQuantityString(
            R.plurals.automation_health_unreadable,
            note.folders,
            note.folders,
        )

        is HealthNote.StoppedBeforeFinishing -> if (note.runs == 1) {
            context.getString(R.string.automation_health_unfinished_single)
        } else {
            context.getString(
                R.string.automation_health_unfinished,
                note.unfinished,
                note.runs,
            )
        }

        is HealthNote.RecentRunsAllFailed -> context.resources.getQuantityString(
            R.plurals.automation_health_all_failed,
            note.runs,
            note.runs,
        )

        HealthNote.LastRunFailed -> context.getString(R.string.automation_health_last_failed)
        is HealthNote.MatchedNothingAfter -> context.resources.getQuantityString(
            R.plurals.automation_health_matched_nothing,
            note.files,
            note.files,
        )
    }

    /**
     * One condition in the words the builder uses: "the type is \"apk\"".
     *
     * The subject and the comparison are their own words, so one sentence covers every
     * combination instead of one per pair. A size and an age go through [Numbers] so their
     * figures keep their order in Arabic.
     */
    fun condition(context: Context, condition: Condition): String = when (condition) {
        is Condition.Name -> context.getString(
            R.string.automation_condition_text,
            context.getString(R.string.automation_subject_name),
            comparison(context, condition.comparison),
            condition.text,
        )

        is Condition.Extension -> context.getString(
            R.string.automation_condition_text,
            context.getString(R.string.automation_subject_type),
            comparison(context, condition.comparison),
            condition.text,
        )

        is Condition.FolderPath -> context.getString(
            R.string.automation_condition_text,
            context.getString(R.string.automation_subject_folder),
            comparison(context, condition.comparison),
            condition.text,
        )

        is Condition.Size -> context.getString(
            R.string.automation_condition_size_is,
            context.getString(
                when (condition.comparison) {
                    NumberComparison.GREATER -> R.string.automation_cmp_bigger
                    NumberComparison.LESS -> R.string.automation_cmp_smaller
                    NumberComparison.EQUALS -> R.string.automation_cmp_exactly
                },
            ),
            context.getString(
                R.string.automation_condition_bytes,
                Numbers.withUnit(condition.bytes.toString()),
            ),
        )

        is Condition.Modified -> context.getString(
            if (condition.comparison == TimeComparison.OLDER_THAN) {
                R.string.automation_condition_older
            } else {
                R.string.automation_condition_newer
            },
            age(context, condition.amount, condition.unit),
        )

        is Condition.Hash -> context.getString(R.string.automation_condition_hash_is, condition.value)
        is Condition.Deletion -> when (condition.kind) {
            DeletionKind.PERMANENT -> context.getString(R.string.automation_condition_was_deleted)
            DeletionKind.IN_BIN -> {
                // A property of a class from another module cannot be smart-cast, so the
                // value is taken once and read from the local.
                val olderThan = condition.olderThan
                if (olderThan == null || olderThan < 0) {
                    context.getString(R.string.automation_condition_sits_in_bin)
                } else {
                    context.getString(
                        R.string.automation_condition_in_bin_older,
                        age(context, olderThan, condition.unit),
                    )
                }
            }
        }
    }

    /** Why a file was or was not taken, in the words the preview shows. */
    fun matchReason(context: Context, reason: MatchReason): String = when (reason) {
        MatchReason.NoConditions -> context.getString(R.string.automation_reason_no_conditions)
        is MatchReason.Matched -> {
            val line = if (reason.negated) {
                context.getString(
                    R.string.automation_reason_none_held,
                    verdicts(context, reason.verdicts),
                )
            } else {
                verdicts(context, reason.verdicts)
            }
            val body = if (reason.blocks > 1) {
                context.getString(
                    R.string.automation_reason_block_of,
                    reason.blockNumber,
                    reason.blocks,
                    line,
                )
            } else {
                line
            }
            if (reason.others > 0) {
                body + context.getString(R.string.automation_reason_and_more, reason.others)
            } else {
                body
            }
        }

        is MatchReason.NotMatched -> {
            // The one that stopped it, or the whole block when the block itself was negated.
            val stopped = reason.verdicts.filterNot { it.holds }.ifEmpty { reason.verdicts }
            val line = context.getString(
                R.string.automation_reason_stopped,
                verdicts(context, stopped),
            )
            context.getString(R.string.automation_reason_block, reason.blockNumber, line)
        }
    }

    /**
     * One rule's totals, in the language that is on.
     *
     * The core counts; the words are here. Every count carries the language's own plural
     * form, and the commonest refusal is named with the same words the run rows use.
     */
    fun totals(context: Context, totals: AutomationReports.Totals): String {
        if (totals.runs == 0) return context.getString(R.string.totals_no_runs)
        val runs = context.resources.getQuantityString(
            R.plurals.totals_runs,
            totals.runs,
            totals.runs,
        )
        if (totals.done + totals.refused == 0) {
            return context.getString(R.string.totals_nothing_matched, runs)
        }
        var line = context.getString(
            R.string.totals_line,
            runs,
            totals.matched,
            totals.done,
            totals.refused,
            totals.successRate,
        )
        if (totals.cleanRuns > 0) {
            line += context.getString(
                R.string.totals_clean,
                context.resources.getQuantityString(
                    R.plurals.totals_clean_runs,
                    totals.cleanRuns,
                    totals.cleanRuns,
                ),
            )
        }
        val average = AutomationReports.duration(totals.averageMillis)
        if (average.isNotEmpty()) line += context.getString(R.string.totals_average, average)
        totals.commonRefusal?.let { common ->
            line += context.getString(R.string.totals_common, runOutcome(context, common))
        }
        return line
    }

    /**
     * The totals as one plain-text report.
     *
     * The same text whether it is shared by hand or written by a schedule, so a report that
     * arrives on its own says exactly what one he asked for says.
     */
    fun summaryText(
        context: Context,
        totals: List<AutomationReports.Totals>,
        writtenAt: Long,
        zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    ): String = buildString {
        val stamp = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm")
            .format(java.time.Instant.ofEpochMilli(writtenAt).atZone(zone))
        val day = java.time.format.DateTimeFormatter.ofPattern("d MMM, HH:mm")
        appendLine(context.getString(R.string.totals_report_title))
        appendLine(context.getString(R.string.totals_report_written, stamp))
        appendLine()
        if (totals.isEmpty()) {
            appendLine(context.getString(R.string.totals_report_nothing))
            return@buildString
        }
        totals.forEach { total ->
            appendLine(total.ruleName)
            appendLine(
                context.getString(
                    R.string.totals_report_rule,
                    context.resources.getQuantityString(
                        R.plurals.totals_runs,
                        total.runs,
                        total.runs,
                    ),
                    total.done,
                    total.refused,
                ),
            )
            val last = day.format(java.time.Instant.ofEpochMilli(total.lastRunAt).atZone(zone))
            val average = AutomationReports.duration(total.averageMillis)
            if (average.isNotEmpty()) {
                appendLine(context.getString(R.string.totals_report_average, average, last))
            } else {
                appendLine(context.getString(R.string.totals_report_last, last))
            }
            total.commonRefusal?.let { common ->
                appendLine(
                    context.getString(R.string.totals_report_common, runOutcome(context, common)),
                )
            }
            appendLine()
        }
    }

    /**
     * The line a notification says when the rule gave none of its own.
     *
     * The numbers are what he asked for, in the order the plan shows them, and each count
     * carries the language's own plural form rather than one English shape for all of them.
     */
    fun summary(context: Context, facts: SummaryFacts): String {
        val separator = context.getString(R.string.automation_list_separator) + " "
        val parts = mutableListOf(
            context.resources.getQuantityString(
                R.plurals.run_notify_matched,
                facts.matched,
                facts.matched,
            ),
            context.resources.getQuantityString(
                R.plurals.run_notify_done,
                facts.done,
                facts.done,
            ),
            context.resources.getQuantityString(
                R.plurals.run_notify_refused,
                facts.refused,
                facts.refused,
            ),
        )
        if (facts.waiting > 0) {
            parts += context.resources.getQuantityString(
                R.plurals.run_notify_waiting,
                facts.waiting,
                facts.waiting,
            )
        }
        if (facts.stopped) parts += context.getString(R.string.run_notify_stopped)
        return context.getString(
            R.string.run_notify_summary,
            facts.ruleName,
            parts.joinToString(separator),
        )
    }

    /** Why a repository, or one template in it, could not be used. */
    fun templateProblem(context: Context, problem: TemplateProblem): String = when (problem) {
        TemplateProblem.NothingAtAddress ->
            context.getString(R.string.template_problem_nothing_there)
        is TemplateProblem.Answered ->
            context.getString(R.string.template_problem_answered, problem.code)
        TemplateProblem.TooLarge ->
            context.getString(R.string.template_problem_too_large, TemplateRepositoryClient.MAX_BYTES / 1024)
        is TemplateProblem.Unreachable ->
            context.getString(R.string.template_problem_unreachable, problem.detail)
        TemplateProblem.NotAManifest -> context.getString(R.string.template_problem_not_manifest)
        TemplateProblem.NoFormat -> context.getString(R.string.template_problem_no_format)
        TemplateProblem.ManifestFromNewerBuild ->
            context.getString(R.string.template_problem_newer_manifest)
        TemplateProblem.NoTemplates -> context.getString(R.string.template_problem_no_templates)
        is TemplateProblem.EntryUnreadable ->
            context.getString(R.string.template_problem_entry_unreadable, problem.number)
        is TemplateProblem.EntryIncomplete ->
            context.getString(R.string.template_problem_entry_incomplete, problem.label)
        is TemplateProblem.EntryOutsideRepository ->
            context.getString(R.string.template_problem_entry_outside, problem.label)
        is TemplateProblem.EntryNoShape ->
            context.getString(R.string.template_problem_entry_no_shape, problem.label)
        is TemplateProblem.EntryFromNewerBuild ->
            context.getString(R.string.template_problem_entry_newer, problem.label)
        is TemplateProblem.EntryOlderShape ->
            context.getString(
                R.string.template_problem_entry_older,
                problem.label,
                problem.version,
            )
        is TemplateProblem.EntryNeedsCapabilities ->
            context.getString(
                R.string.template_problem_entry_needs,
                problem.label,
                problem.needs,
            )
    }

    /** What a run did to one file, in the language that is on. */
    fun runOutcome(context: Context, outcome: RunOutcome): String = when (outcome) {
        is RunOutcome.Moved -> context.getString(R.string.run_outcome_moved, outcome.to)
        is RunOutcome.Copied ->
            if (outcome.attempts > 1) {
                context.getString(
                    R.string.run_outcome_copied_retried,
                    outcome.to,
                    outcome.attempts,
                )
            } else {
                context.getString(R.string.run_outcome_copied, outcome.to)
            }
        is RunOutcome.Renamed -> context.getString(R.string.run_outcome_renamed, outcome.to)
        is RunOutcome.Tagged -> context.getString(R.string.run_outcome_tagged, outcome.tag)
        RunOutcome.InBin -> context.getString(R.string.run_outcome_in_bin)
        RunOutcome.DeletedForGood -> context.getString(R.string.run_outcome_deleted)
        RunOutcome.WaitingForApproval -> context.getString(R.string.run_outcome_waiting)
        is RunOutcome.InCollection ->
            context.getString(R.string.run_outcome_collection, outcome.name)
        RunOutcome.InFavourites -> context.getString(R.string.run_outcome_favourites)
        is RunOutcome.Compressed ->
            context.getString(R.string.run_outcome_compressed, outcome.to)
        is RunOutcome.Unpacked ->
            if (outcome.failed > 0) {
                context.getString(
                    R.string.run_outcome_unpacked_some_failed,
                    outcome.files,
                    outcome.into,
                    outcome.failed,
                )
            } else {
                context.getString(R.string.run_outcome_unpacked, outcome.files, outcome.into)
            }
        RunOutcome.ReportWritten -> context.getString(R.string.run_outcome_report_written)
        is RunOutcome.StoppedAbove ->
            context.getString(R.string.run_outcome_stopped, outcome.matched, outcome.limit)
        // Already words, in the language that was on when they were made.
        is RunOutcome.Said -> outcome.text
        is RunOutcome.Legacy -> outcome.text
        is RunOutcome.Refused -> refusalReason(context, outcome.reason)
    }

    /**
     * Why a run would not do something to a file.
     *
     * The `when` is exhaustive on purpose: a new reason is a new line here and a new entry in
     * the three string files, so no language can quietly fall back to English.
     */
    fun refusalReason(context: Context, reason: RefusalReason): String = when (reason) {
        RefusalReason.BinUnavailable -> context.getString(R.string.run_refused_bin_unavailable)
        RefusalReason.BinCopyKeptFileStays -> context.getString(R.string.run_refused_bin_copy_kept)
        RefusalReason.BinSwitchedOff -> context.getString(R.string.run_refused_bin_off)
        RefusalReason.DeleteFailed -> context.getString(R.string.run_refused_delete)
        RefusalReason.DeleteNeedsApproval ->
            context.getString(R.string.run_refused_delete_needs_approval)
        RefusalReason.OriginalUnreadable ->
            context.getString(R.string.run_refused_original_unreadable)
        is RefusalReason.CopyMissing ->
            context.getString(R.string.run_refused_copy_missing, reason.path)
        is RefusalReason.CopyDifferentSize ->
            context.getString(R.string.run_refused_copy_size, reason.path)
        is RefusalReason.CopyDifferentBytes ->
            context.getString(R.string.run_refused_copy_bytes, reason.path)
        RefusalReason.PatternLeftNameEmpty -> context.getString(R.string.run_refused_pattern_empty)
        RefusalReason.NameNotUsable -> context.getString(R.string.run_refused_name_not_usable)
        RefusalReason.NameTaken -> context.getString(R.string.run_refused_name_taken)
        RefusalReason.RenameFailed -> context.getString(R.string.run_refused_rename)
        RefusalReason.MoveNeedsFullPath -> context.getString(R.string.run_refused_move_needs_path)
        RefusalReason.AlreadyInThatFolder -> context.getString(R.string.run_refused_already_there)
        RefusalReason.DestinationNotMade ->
            context.getString(R.string.run_refused_destination_not_made)
        is RefusalReason.CopySizeDiffers ->
            context.getString(R.string.run_refused_copy_size_differs)
        RefusalReason.CopyKeptOriginalStays ->
            context.getString(R.string.run_refused_copy_kept_original)
        is RefusalReason.MoveFailed ->
            context.getString(R.string.run_refused_move_failed, reason.detail)
        RefusalReason.CopyNoDestination ->
            context.getString(R.string.run_refused_copy_no_destination)
        is RefusalReason.WouldCopyIntoWatched ->
            context.getString(R.string.run_refused_copy_watched, reason.folder)
        is RefusalReason.CopyFailed ->
            if (reason.attempts > 1) {
                context.getString(R.string.run_refused_copy_failed_tries, reason.attempts)
            } else {
                context.getString(R.string.run_refused_copy_failed)
            }
        RefusalReason.AlreadyCopiedOnce ->
            context.getString(R.string.run_refused_already_copied)
        RefusalReason.ZipFolderNotMade -> context.getString(R.string.run_refused_zip_folder)
        is RefusalReason.ZipFailed ->
            context.getString(R.string.run_refused_zip_failed, reason.detail)
        RefusalReason.UnpackFolderNotMade -> context.getString(R.string.run_refused_unpack_folder)
        RefusalReason.ArchiveFolderNotMade ->
            context.getString(R.string.run_refused_archive_folder)
        RefusalReason.ArchiveHeldNothing -> context.getString(R.string.run_refused_archive_empty)
        is RefusalReason.UnpackFailed ->
            context.getString(R.string.run_refused_unpack_failed, reason.detail)
        RefusalReason.TagNoName -> context.getString(R.string.run_refused_tag_no_name)
        RefusalReason.TagsUnreachable -> context.getString(R.string.run_refused_tags_unreachable)
        RefusalReason.TagNotAdded -> context.getString(R.string.run_refused_tag_failed)
        RefusalReason.FavouritesUnreachable ->
            context.getString(R.string.run_refused_favourites_unreachable)
        RefusalReason.FavouriteNotAdded ->
            context.getString(R.string.run_refused_favourite_failed)
        RefusalReason.CollectionNoName ->
            context.getString(R.string.run_refused_collection_no_name)
        RefusalReason.CollectionsUnreachable ->
            context.getString(R.string.run_refused_collections_unreachable)
        RefusalReason.CollectionNotAdded ->
            context.getString(R.string.run_refused_collection_failed)
        RefusalReason.NoIndexGroupChosen -> context.getString(R.string.run_refused_no_group)
        RefusalReason.ReindexUnavailable ->
            context.getString(R.string.run_refused_reindex_unavailable)
        // The rebuild reported its own line, already in the language that is on.
        is RefusalReason.ReindexFailed -> reason.line
        RefusalReason.ReportNotWritten -> context.getString(R.string.run_refused_report_failed)
        RefusalReason.ReportFolderNotMade ->
            context.getString(R.string.run_refused_report_folder)
    }

    /** Why a file, or one rule in it, did not come in. */
    fun refusal(context: Context, refusal: ImportRefusal): String = when (refusal) {
        ImportRefusal.NotARuleFile -> context.getString(R.string.automation_transfer_not_rule_file)
        ImportRefusal.FromNewerBuild -> context.getString(R.string.automation_transfer_newer_file)
        ImportRefusal.NoRules -> context.getString(R.string.automation_transfer_no_rules)
        is ImportRefusal.UnreadableRule ->
            context.getString(R.string.automation_transfer_rule_unreadable, refusal.number)
        is ImportRefusal.RuleFromNewerBuild ->
            context.getString(R.string.automation_transfer_rule_newer, refusal.name)
    }

    private fun verdicts(context: Context, verdicts: List<ConditionVerdict>): String =
        verdicts.joinToString(context.getString(R.string.automation_list_separator) + " ") { verdict ->
            val text = condition(context, verdict.condition)
            if (verdict.holds) text else context.getString(R.string.automation_reason_not, text)
        }

    private fun comparison(context: Context, comparison: TextComparison): String =
        context.getString(
            when (comparison) {
                TextComparison.IS -> R.string.automation_cmp_is
                TextComparison.IS_NOT -> R.string.automation_cmp_is_not
                TextComparison.CONTAINS -> R.string.automation_cmp_contains
                TextComparison.DOES_NOT_CONTAIN -> R.string.automation_cmp_does_not_contain
                TextComparison.STARTS_WITH -> R.string.automation_cmp_starts_with
                TextComparison.ENDS_WITH -> R.string.automation_cmp_ends_with
                TextComparison.MATCHES -> R.string.automation_cmp_matches
            },
        )

    private fun age(context: Context, amount: Int, unit: AgeUnit): String =
        context.resources.getQuantityString(
            if (unit == AgeUnit.DAYS) {
                R.plurals.automation_age_days
            } else {
                R.plurals.automation_age_months
            },
            amount,
            amount,
        )
}
