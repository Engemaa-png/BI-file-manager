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

    fun problems(rule: AutomationRule): List<String> {
        val problems = mutableListOf<String>()
        if (rule.name.isBlank()) problems += "Give the rule a name."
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
            when (action) {
                is AutomationAction.Rename -> if (!usablePattern(action.pattern)) {
                    problems += "The rename pattern is empty or holds a slash."
                }
                is AutomationAction.CopyTo -> AutomationCopyGuard.problem(rule, action.destination)
                    ?.let { problems += it }
                else -> Unit
            }
        }
        return problems
    }

    /** A rule can be saved once nothing is wrong with it. */
    fun isUsable(rule: AutomationRule): Boolean = problems(rule).isEmpty()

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
        AutomationTrigger.OnDemand, AutomationTrigger.OnFolderChange -> null
    }

    private fun problemOf(condition: Condition): String? = when (condition) {
        is Condition.Name -> if (condition.text.isBlank()) "A name condition needs a value." else null
        is Condition.Extension -> if (condition.text.isBlank()) "A type condition needs a value." else null
        is Condition.FolderPath ->
            if (condition.text.isBlank()) "A folder condition needs a value." else null
        is Condition.Size -> if (condition.bytes < 0) "A size condition cannot be negative." else null
        is Condition.Modified -> if (condition.amount < 0) {
            "A date condition cannot be negative."
        } else {
            null
        }
        is Condition.Deletion ->
            if (condition.olderThan != null && condition.olderThan < 0) {
                "A date condition cannot be negative."
            } else {
                null
            }
    }
}
