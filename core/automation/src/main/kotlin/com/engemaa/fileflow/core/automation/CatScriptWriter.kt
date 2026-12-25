package com.engemaa.fileflow.core.automation

/**
 * A rule written back out as a script.
 *
 * The design asks that anything built by tapping is always shown as code. The reverse is not
 * always possible, and this says so rather than guessing: a rule that uses something the
 * language cannot say - a second condition block, a negated block, a hash or a bin condition, a
 * regular expression, a rebuild of an index group - is answered with the reason, not with a
 * script that would read back as a different rule. A wrong script is worse than no script,
 * because it looks like the rule he made.
 */
sealed interface CatScriptWritten {

    data class Text(val script: String) : CatScriptWritten

    /** Why this rule cannot be said in the language yet, in the words the screen shows. */
    data class Cannot(val reason: String) : CatScriptWritten
}

object CatScriptWriter {

    fun write(rule: AutomationRule): CatScriptWritten {
        if (rule.blocks.size > 1) {
            return CatScriptWritten.Cannot(
                "this rule has more than one group of conditions, and the language has one where line",
            )
        }
        rule.blocks.firstOrNull()?.let { block ->
            if (block.negate) {
                return CatScriptWritten.Cannot(
                    "this rule's conditions are inverted, and the language cannot say that yet",
                )
            }
            block.conditions.forEach { condition ->
                when (condition) {
                    is Condition.Hash -> return CatScriptWritten.Cannot(
                        "a rule that asks about a file's contents cannot be written as a script yet",
                    )
                    is Condition.Deletion -> return CatScriptWritten.Cannot(
                        "a rule that asks about the bin cannot be written as a script yet",
                    )
                    is Condition.FolderPath -> return CatScriptWritten.Cannot(
                        "a rule that asks about a file's folder cannot be written as a script yet",
                    )
                    is Condition.Name, is Condition.Extension,
                    is Condition.Size, is Condition.Modified -> Unit
                }
                if (condition is Condition.Name && condition.comparison == TextComparison.MATCHES) {
                    return CatScriptWritten.Cannot(
                        "a rule with a regular expression cannot be written as a script yet",
                    )
                }
                if (condition is Condition.Extension && condition.comparison == TextComparison.MATCHES) {
                    return CatScriptWritten.Cannot(
                        "a rule with a regular expression cannot be written as a script yet",
                    )
                }
            }
        }
        rule.actions.forEach { action ->
            when (action.id) {
                ActionIds.REINDEX_GROUP -> return CatScriptWritten.Cannot(
                    "rebuilding an index group cannot be written as a script yet",
                )
                ActionIds.DELETE -> return CatScriptWritten.Cannot(
                    "this rule still holds an old permanent delete, which the language refuses",
                )
                ActionIds.MOVE_TO_BIN, ActionIds.RENAME, ActionIds.COPY_TO, ActionIds.MOVE_TO,
                ActionIds.ADD_TAG, ActionIds.ADD_TO_FAVOURITES, ActionIds.ADD_TO_COLLECTION,
                ActionIds.COMPRESS, ActionIds.EXTRACT, ActionIds.NOTIFY, ActionIds.REPORT -> Unit
                else -> return CatScriptWritten.Cannot(
                    "the action \"${action.id}\" cannot be written as a script yet",
                )
            }
        }

        val lines = mutableListOf<String>()
        lines += "rule \"${rule.name}\" {"
        lines += "  when " + when (val trigger = rule.trigger) {
            AutomationTrigger.OnDemand -> "manual"
            AutomationTrigger.OnFolderChange -> "on folder change"
            AutomationTrigger.OnCharge -> "on charge"
            is AutomationTrigger.OnLowStorage -> "low storage"
            is AutomationTrigger.OnFileCount -> "more than ${trigger.files} files"
            is AutomationTrigger.EveryHours -> when (trigger.hours) {
                1 -> "every hour"
                24 -> "every day"
                168 -> "every week"
                else -> "every ${trigger.hours} hours"
            }
            is AutomationTrigger.AtTime -> return CatScriptWritten.Cannot(
                "a rule that runs at a time of day cannot be written as a script yet",
            )
            else -> return CatScriptWritten.Cannot(
                "this rule's schedule cannot be written as a script yet",
            )
        }
        rule.folders.forEach { folder ->
            lines += "  from \"$folder\" " + if (rule.includeSubfolders) "recursive" else "flat"
        }
        rule.blocks.firstOrNull()?.conditions?.takeIf { it.isNotEmpty() }?.let { conditions ->
            lines += "  where " + conditions.joinToString(" and ") { condition(it) }
        }
        rule.grouping?.let { grouping ->
            lines += "  group by " + when (val how = grouping.grouping) {
                Grouping.ByHash -> "hash"
                is Grouping.ByNameBefore -> "name_before(\"${how.separator}\")"
            } + " except " + when (grouping.keep) {
                Keep.OLDEST -> "oldest"
                Keep.NEWEST -> "newest"
            } + " ${grouping.howMany}"
        }
        rule.actions.forEach { action ->
            lines += "  " + action(action)
        }
        if (rule.stopAbove > 0) lines += "  limit ${rule.stopAbove}"
        lines += "}"
        return CatScriptWritten.Text(lines.joinToString("\n"))
    }

    private fun condition(condition: Condition): String = when (condition) {
        is Condition.Name -> "name ${comparison(condition.comparison)} \"${condition.text}\""
        is Condition.Extension -> "ext ${comparison(condition.comparison)} \"${condition.text}\""
        is Condition.Size -> "size ${sizeComparison(condition.comparison)} ${size(condition.bytes)}"
        is Condition.Modified ->
            "age ${if (condition.comparison == TimeComparison.OLDER_THAN) ">" else "<"} " +
                if (condition.unit == AgeUnit.DAYS) {
                    "${condition.amount}d"
                } else {
                    "${condition.amount}m"
                }
        else -> ""
    }

    private fun comparison(comparison: TextComparison): String = when (comparison) {
        TextComparison.IS -> "=="
        TextComparison.IS_NOT -> "!="
        TextComparison.CONTAINS -> "contains"
        TextComparison.DOES_NOT_CONTAIN -> "contains not"
        TextComparison.STARTS_WITH -> "starts"
        TextComparison.ENDS_WITH -> "ends"
        TextComparison.MATCHES -> "matches"
    }

    private fun sizeComparison(comparison: NumberComparison): String = when (comparison) {
        NumberComparison.GREATER -> ">"
        NumberComparison.LESS -> "<"
        NumberComparison.EQUALS -> "=="
    }

    /** The biggest unit that leaves a whole number, so 1048576 bytes is written as 1mb. */
    private fun size(bytes: Long): String = when {
        bytes > 0 && bytes % (1024L * 1024 * 1024) == 0L -> "${bytes / (1024L * 1024 * 1024)}gb"
        bytes > 0 && bytes % (1024L * 1024) == 0L -> "${bytes / (1024L * 1024)}mb"
        bytes > 0 && bytes % 1024L == 0L -> "${bytes / 1024L}kb"
        else -> "${bytes}b"
    }

    private fun action(action: AutomationAction): String = when (action.id) {
        ActionIds.MOVE_TO_BIN -> "do quarantine"
        ActionIds.MOVE_TO -> "do move to \"${action.value(ActionIds.DESTINATION)}\""
        ActionIds.COPY_TO -> "do copy to \"${action.value(ActionIds.DESTINATION)}\""
        ActionIds.RENAME -> "do rename \"${action.value(ActionIds.PATTERN)}\""
        ActionIds.ADD_TAG -> "do tag \"${action.value(ActionIds.TAG)}\""
        ActionIds.ADD_TO_FAVOURITES -> "do favourite"
        ActionIds.ADD_TO_COLLECTION -> "do collection \"${action.value(ActionIds.COLLECTION)}\""
        ActionIds.COMPRESS -> "do zip \"${action.value(ActionIds.FOLDER)}\""
        ActionIds.EXTRACT -> "do extract \"${action.value(ActionIds.FOLDER)}\""
        ActionIds.NOTIFY -> "do notify \"${action.value(ActionIds.MESSAGE)}\""
        ActionIds.REPORT -> "do report \"${action.value(ActionIds.FOLDER)}\""
        else -> ""
    }
}
