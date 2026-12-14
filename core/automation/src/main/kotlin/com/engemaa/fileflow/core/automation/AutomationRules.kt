package com.engemaa.fileflow.core.automation

/**
 * What is wrong with a rule, in the words the builder shows.
 *
 * Every problem here is something that would make the rule do nothing or do
 * something surprising, so the builder refuses to save while any of them stands.
 * The list is complete rather than first-wins, so the user sees everything that
 * needs fixing at once instead of one item per attempt.
 */
object AutomationRules {

    /** The suffix a copy gets, so the two are told apart in a list of rules. */
    const val COPY_SUFFIX = " (copy)"

    /**
     * A copy of a rule: a new rule of its own, switched off.
     *
     * Switching the copy off is deliberate. A duplicate is made to be changed, and a rule
     * that starts acting the moment it is created is the one way a copy could touch files
     * before anyone read it.
     */
    fun duplicated(rule: AutomationRule): AutomationRule = rule.copy(
        id = java.util.UUID.randomUUID().toString(),
        name = rule.name + COPY_SUFFIX,
        enabled = false,
    )

    fun problems(rule: AutomationRule): List<String> {
        val problems = mutableListOf<String>()
        if (rule.name.isBlank()) problems += "Give the rule a name."
        if (rule.enabled && rule.needsDryRun) {
            problems += "Run a dry run of this rule before switching it on: it came from a template."
        }
        if (rule.folders.isEmpty()) {
            problems += "Pick at least one folder for the rule to work in."
        } else if (rule.folders.any { it.isBlank() }) {
            problems += "One of the folders is empty."
        }
        if (rule.blocks.isEmpty()) {
            problems += "Add at least one block of conditions, or the rule would match nothing."
        }
        rule.blocks.forEachIndexed { index, block ->
            if (block.conditions.isEmpty()) {
                problems += "Block " + (index + 1) + " has no conditions in it."
            }
            block.conditions.forEach { condition ->
                problemOf(condition)?.let { problems += it }
            }
        }
        problemOfTrigger(rule.trigger)?.let { problems += it }
        if (rule.actions.isEmpty()) {
            problems += "Add at least one action for the rule to take."
        }
        rule.actions.forEach { action ->
            problems += ActionRegistry.problems(action)
            if (action.id == ActionIds.COPY_TO) {
                AutomationCopyGuard.problem(rule, action.value(ActionIds.DESTINATION))
                    ?.let { problems += it }
            }
        }
        return problems
    }

    /** A rule can be saved once nothing is wrong with it. */
    fun isUsable(rule: AutomationRule): Boolean = problems(rule).isEmpty()

    /** A text condition needs a value, and a regular expression needs one that compiles. */
    private fun textProblem(comparison: TextComparison, text: String, what: String): String? = when {
        text.isBlank() -> "A " + what + " condition needs a value."
        comparison == TextComparison.MATCHES && runCatching { Regex(text) }.isFailure ->
            "That is not a regular expression the app can read."
        else -> null
    }

    /**
     * The pattern language is the one a rename already uses, so the check is the
     * same one: a pattern has to leave a name behind and cannot carry a slash.
     */
    fun usablePattern(pattern: String): Boolean {
        val trimmed = pattern.trim()
        return trimmed.isNotEmpty() && !trimmed.contains('/') && !trimmed.contains('\\')
    }

    private fun problemOfTrigger(trigger: AutomationTrigger): String? = when (trigger) {
        is AutomationTrigger.AtTime ->
            if (trigger.hour !in 0..23 || trigger.minute !in 0..59) {
                "Pick a time of day that exists."
            } else {
                null
            }
        is AutomationTrigger.EveryHours ->
            if (trigger.hours < 1) "Run it at least once an hour." else null
        is AutomationTrigger.OnLowStorage ->
            if (trigger.freeGigabytes < 1) "Ask for at least 1 GB of free space." else null
        is AutomationTrigger.OnFileCount ->
            if (trigger.files < 1) "Ask for at least 1 file." else null
        AutomationTrigger.OnDemand,
        AutomationTrigger.OnFolderChange,
        AutomationTrigger.OnCharge,
        AutomationTrigger.AfterIndexScan,
        -> null
    }

    private fun problemOf(condition: Condition): String? = when (condition) {
        is Condition.Name -> textProblem(condition.comparison, condition.text, "name")
        is Condition.Extension -> textProblem(condition.comparison, condition.text, "type")
        is Condition.FolderPath -> textProblem(condition.comparison, condition.text, "folder")
        is Condition.Size -> if (condition.bytes < 0) "A size condition cannot be negative." else null
        is Condition.Modified -> if (condition.amount < 0) {
            "A date condition cannot be negative."
        } else {
            null
        }
        is Condition.Hash -> when {
            condition.value.isBlank() -> "A content condition needs a hash to compare with."
            !condition.value.trim().matches(Regex("[0-9a-fA-F]{64}")) ->
                "A content condition needs a SHA-256 hash: 64 hexadecimal characters."
            else -> null
        }
        is Condition.Deletion ->
            if (condition.olderThan != null && condition.olderThan < 0) {
                "A date condition cannot be negative."
            } else {
                null
            }
    }
}
