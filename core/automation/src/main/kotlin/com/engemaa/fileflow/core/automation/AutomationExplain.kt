package com.engemaa.fileflow.core.automation

import java.time.Instant

/** One condition, and whether the file it was asked about meets it. */
data class ConditionVerdict(val text: String, val holds: Boolean)

/**
 * Why a block did or did not take a file, in the words a person reads.
 *
 * The plan asks for an explanation per matched file, and for the excluded files
 * too. It is built from the same evaluator the run uses, so the reason shown is the
 * reason the run acted on: an explanation computed by a second piece of code could
 * disagree with what actually happened, which is worse than no explanation.
 */
data class BlockExplanation(
    val blockNumber: Int,
    val negated: Boolean,
    val verdicts: List<ConditionVerdict>,
    val matched: Boolean,
) {
    /** One line: the conditions that were met, or the one that stopped it. */
    fun line(): String {
        val joined = verdicts.joinToString(", ") { verdict ->
            (if (verdict.holds) "" else "not ") + verdict.text
        }
        return if (matched) {
            if (negated) "none of these held: " + joined else joined
        } else {
            "stopped by " + verdicts.filterNot { it.holds }.joinToString(", ") { it.text }
                .ifEmpty { joined }
        }
    }
}

object AutomationExplainer {

    /** Every block, with each condition's verdict, for one file. */
    fun explain(
        rule: AutomationRule,
        file: AutomationFile,
        now: Instant = Instant.now(),
    ): List<BlockExplanation> = rule.blocks.mapIndexed { index, block ->
        val verdicts = block.conditions.map { condition ->
            ConditionVerdict(describe(condition), condition.holdsFor(file, now))
        }
        BlockExplanation(
            blockNumber = index + 1,
            negated = block.negate,
            verdicts = verdicts,
            matched = block.holdsFor(file, now),
        )
    }

    /**
     * Why this file is acted on, or why it is not.
     *
     * A rule with no conditions matches nothing, and that is said rather than
     * leaving an empty explanation to be interpreted.
     */
    fun reason(rule: AutomationRule, file: AutomationFile, now: Instant = Instant.now()): String {
        if (rule.blocks.isEmpty()) return "the rule has no conditions"
        val blocks = explain(rule, file, now)
        val matched = blocks.firstOrNull { it.matched }
        return if (matched != null) {
            val others = blocks.count { it.matched }
            val line = matched.line()
            // Which block took the file is worth saying whenever there is more than one,
            // because two blocks of a rule can mean quite different things.
            if (blocks.size > 1) {
                "block " + matched.blockNumber + " of " + blocks.size + ": " + line +
                    (if (others > 1) " (and " + (others - 1) + " more)" else "")
            } else {
                line
            }
        } else {
            val closest = blocks.firstOrNull { it.verdicts.isNotEmpty() } ?: blocks.first()
            "block " + closest.blockNumber + ": " + closest.line()
        }
    }

    /** One condition in the words the builder uses. */
    fun describe(condition: Condition): String = when (condition) {
        is Condition.Name -> "the name " + comparisonWord(condition.comparison) + " " +
            quote(condition.text)
        is Condition.Extension -> "the type " + comparisonWord(condition.comparison) + " " +
            quote(condition.text)
        is Condition.FolderPath -> "the folder " + comparisonWord(condition.comparison) + " " +
            quote(condition.text)
        is Condition.Size -> "the size is " + when (condition.comparison) {
            NumberComparison.GREATER -> "more than " + condition.bytes + " bytes"
            NumberComparison.LESS -> "less than " + condition.bytes + " bytes"
            NumberComparison.EQUALS -> "exactly " + condition.bytes + " bytes"
        }
        is Condition.Modified -> "it changed " + when (condition.comparison) {
            TimeComparison.OLDER_THAN -> "more than "
            TimeComparison.NEWER_THAN -> "within the last "
        } + condition.amount + " " + unitWord(condition.amount, condition.unit) + " ago"
        is Condition.Hash -> "the contents are \"" + condition.value + "\""
        is Condition.Deletion -> when (condition.kind) {
            DeletionKind.PERMANENT -> "it was deleted for good"
            DeletionKind.IN_BIN -> "it is in the bin" + (condition.olderThan?.let {
                " and has been there more than " + it + " " + unitWord(it, condition.unit)
            } ?: "")
        }
    }

    private fun quote(text: String) = "\"" + text + "\""

    private fun comparisonWord(comparison: TextComparison): String = when (comparison) {
        TextComparison.IS -> "is"
        TextComparison.IS_NOT -> "is not"
        TextComparison.CONTAINS -> "contains"
        TextComparison.DOES_NOT_CONTAIN -> "does not contain"
        TextComparison.STARTS_WITH -> "starts with"
        TextComparison.ENDS_WITH -> "ends with"
        TextComparison.MATCHES -> "matches the pattern"
    }

    private fun unitWord(amount: Int, unit: AgeUnit): String = when (unit) {
        AgeUnit.DAYS -> if (amount == 1) "day" else "days"
        AgeUnit.MONTHS -> if (amount == 1) "month" else "months"
    }
}
