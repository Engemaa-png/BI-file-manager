package com.engemaa.fileflow.core.automation

/**
 * What is wrong with a rule, as reasons the builder puts into words.
 *
 * Every problem here is something that would make the rule do nothing or do
 * something surprising, so the builder refuses to save while any of them stands.
 * The list is complete rather than first-wins, so the user sees everything that
 * needs fixing at once instead of one item per attempt.
 *
 * None of the sentences are here. Each entry is a [RuleProblem], and the app says
 * what it means in the language the phone is speaking.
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

    fun problems(rule: AutomationRule): List<RuleProblem> {
        val problems = mutableListOf<RuleProblem>()
        if (rule.name.isBlank()) problems += RuleProblem.NameBlank
        if (rule.enabled && rule.needsDryRun) {
            problems += RuleProblem.NeedsDryRun
        }
        if (rule.folders.isEmpty()) {
            problems += RuleProblem.NoFolders
        } else if (rule.folders.any { it.isBlank() }) {
            problems += RuleProblem.BlankFolder
        }
        if (rule.blocks.isEmpty()) {
            problems += RuleProblem.NoBlocks
        }
        rule.blocks.forEachIndexed { index, block ->
            if (block.conditions.isEmpty()) {
                problems += RuleProblem.EmptyBlock(index + 1)
            }
            block.conditions.forEach { condition ->
                problemOf(condition)?.let { problems += it }
            }
        }
        problemOfTrigger(rule.trigger)?.let { problems += it }
        if (rule.actions.isEmpty()) {
            problems += RuleProblem.NoActions
        }
        rule.actions.forEach { action ->
            problems += ActionRegistry.problems(action)
                .map { problem -> RuleProblem.BadAction(action.id, problem) }
            if (action.id == ActionIds.COPY_TO) {
                AutomationCopyGuard.problem(rule, action.value(ActionIds.DESTINATION))
                    ?.let { problems += it }
            }
        }
        // One reason is one line in the builder: the copy check and the field check can
        // both notice the same empty destination, and saying it twice reads as two faults.
        return problems.distinct()
    }

    /** A rule can be saved once nothing is wrong with it. */
    fun isUsable(rule: AutomationRule): Boolean = problems(rule).isEmpty()

    /** A text condition needs a value, and a regular expression needs one that compiles. */
    private fun textProblem(
        comparison: TextComparison,
        text: String,
        subject: ConditionSubject,
    ): RuleProblem? = when {
        text.isBlank() -> RuleProblem.ConditionNeedsValue(subject)
        comparison == TextComparison.MATCHES && runCatching { Regex(text) }.isFailure ->
            RuleProblem.ConditionNotARegex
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

    private fun problemOfTrigger(trigger: AutomationTrigger): RuleProblem? = when (trigger) {
        is AutomationTrigger.AtTime ->
            if (trigger.hour !in 0..23 || trigger.minute !in 0..59) {
                RuleProblem.TriggerTimeImpossible
            } else {
                null
            }
        is AutomationTrigger.EveryHours ->
            if (trigger.hours < 1) RuleProblem.TriggerTooFewHours else null
        is AutomationTrigger.OnLowStorage ->
            if (trigger.freeGigabytes < 1) {
                RuleProblem.TriggerTooLittleFreeSpace(trigger.freeGigabytes)
            } else {
                null
            }
        is AutomationTrigger.OnFileCount ->
            if (trigger.files < 1) RuleProblem.TriggerTooFewFiles(trigger.files) else null
        AutomationTrigger.OnDemand,
        AutomationTrigger.OnFolderChange,
        AutomationTrigger.OnCharge,
        AutomationTrigger.AfterIndexScan,
        -> null
    }

    private fun problemOf(condition: Condition): RuleProblem? = when (condition) {
        is Condition.Name -> textProblem(condition.comparison, condition.text, ConditionSubject.NAME)
        is Condition.Extension ->
            textProblem(condition.comparison, condition.text, ConditionSubject.TYPE)
        is Condition.FolderPath ->
            textProblem(condition.comparison, condition.text, ConditionSubject.FOLDER)
        is Condition.Size -> if (condition.bytes < 0) RuleProblem.NegativeSize else null
        is Condition.Modified -> if (condition.amount < 0) RuleProblem.NegativeDate else null
        is Condition.Hash -> when {
            condition.value.isBlank() -> RuleProblem.HashMissing
            !condition.value.trim().matches(Regex("[0-9a-fA-F]{64}")) -> RuleProblem.HashNotSha256
            else -> null
        }
        is Condition.Deletion ->
            if (condition.olderThan != null && condition.olderThan < 0) {
                RuleProblem.NegativeDate
            } else {
                null
            }
    }
}
