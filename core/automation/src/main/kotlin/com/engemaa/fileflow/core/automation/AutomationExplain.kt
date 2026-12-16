package com.engemaa.fileflow.core.automation

import java.time.Instant

/** One condition, and whether the file it was asked about meets it. */
data class ConditionVerdict(val condition: Condition, val holds: Boolean)

/**
 * Why a block did or did not take a file.
 *
 * It is built from the same evaluator the run uses, so the reason shown is the reason
 * the run acted on: an explanation computed by a second piece of code could disagree
 * with what actually happened, which is worse than no explanation.
 */
data class BlockExplanation(
    val blockNumber: Int,
    val negated: Boolean,
    val verdicts: List<ConditionVerdict>,
    val matched: Boolean,
)

/**
 * Why a file is acted on, or why it is not.
 *
 * The plan asks for an explanation per matched file, and for the excluded files too. It is
 * data rather than a sentence: the app says it in the phone's language, and the conditions
 * it names are the ones the run read. [others] counts the other blocks that would also have
 * taken the file, which is worth saying whenever a rule has more than one block.
 */
sealed interface MatchReason {

    /** The rule has no conditions, so nothing could ever match. */
    data object NoConditions : MatchReason

    /** A block took the file. */
    data class Matched(
        val blockNumber: Int,
        val blocks: Int,
        val verdicts: List<ConditionVerdict>,
        val negated: Boolean,
        val others: Int,
    ) : MatchReason

    /** No block took it; [blockNumber] is the one that came closest. */
    data class NotMatched(
        val blockNumber: Int,
        val blocks: Int,
        val verdicts: List<ConditionVerdict>,
        val negated: Boolean,
    ) : MatchReason
}

object AutomationExplainer {

    /** Every block, with each condition's verdict, for one file. */
    fun explain(
        rule: AutomationRule,
        file: AutomationFile,
        now: Instant = Instant.now(),
    ): List<BlockExplanation> = rule.blocks.mapIndexed { index, block ->
        val verdicts = block.conditions.map { condition ->
            ConditionVerdict(condition, condition.holdsFor(file, now))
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
    fun reason(rule: AutomationRule, file: AutomationFile, now: Instant = Instant.now()): MatchReason {
        if (rule.blocks.isEmpty()) return MatchReason.NoConditions
        val blocks = explain(rule, file, now)
        val matched = blocks.firstOrNull { it.matched }
        return if (matched != null) {
            MatchReason.Matched(
                blockNumber = matched.blockNumber,
                blocks = blocks.size,
                verdicts = matched.verdicts,
                negated = matched.negated,
                others = blocks.count { it.matched } - 1,
            )
        } else {
            val closest = blocks.firstOrNull { it.verdicts.isNotEmpty() } ?: blocks.first()
            MatchReason.NotMatched(
                blockNumber = closest.blockNumber,
                blocks = blocks.size,
                verdicts = closest.verdicts,
                negated = closest.negated,
            )
        }
    }
}
