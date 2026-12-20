package com.engemaa.fileflow.core.model

/**
 * What the app may offer to do about an operation that did not finish.
 *
 * The list is short on purpose. A choice is only here if the app can actually
 * carry it out with what the journal kept, because an offer the app cannot keep
 * is worse than no offer at all.
 */
enum class RecoveryChoice {
    /** Run the operation again. Only for work that can be repeated safely. */
    TRY_AGAIN,

    /** Accept what finished and stop worrying about the rest. */
    KEEP_PARTIAL,

    /** Put the notice away. It stays in the operation history. */
    DISMISS,
}

/**
 * What the app says about one unfinished operation, in words a person can read
 * at the moment they open the app.
 */
/** How far an unfinished operation got, which is what the notice is named after. */
enum class RecoveryKind {
    /** Nothing was attempted, so nothing is half done. */
    NOT_STARTED,

    /** Some items are not accounted for: the app cannot prove they landed. */
    INTERRUPTED,

    /** It stopped with the counts adding up. */
    UNFINISHED,
}

/**
 * What happened, as facts rather than as a sentence.
 *
 * This module has no resources and no language, so it cannot write the notice. It says what
 * happened - how many items, how many failed, how many are unknown, when it started - and
 * the screen writes the sentence in the language that is on. Storing a finished English
 * sentence here is what made the recovery dialog English in every language.
 */
data class RecoveryFacts(
    val operation: String,
    val source: String,
    val destination: String?,
    val startedAt: Long,
    val now: Long,
    val total: Int,
    val completed: Int,
    val failed: Int,
    val unaccounted: Int,
    val allAttempted: Boolean,
    val nothingAttempted: Boolean,
    val uncertain: Boolean,
)

data class RecoveryNotice(
    val entryId: String,
    val kind: RecoveryKind,
    val facts: RecoveryFacts,
    val choices: List<RecoveryChoice>,
)

/**
 * Turns a journal entry into the sentence the app shows and the choices it may
 * offer.
 *
 * The rule this file exists to keep: an operation whose worker stopped without
 * an error is never described as finished. If the counts do not add up, the
 * work is uncertain, and the sentence says so.
 */
object RecoveryRules {

    /** How long a stretch reads as "a moment ago" rather than a time of day. */
    private const val RECENT_MS = 60_000L

    /**
     * The notice for one entry, or null when there is nothing to say because the
     * operation is not open any more.
     */
    fun noticeFor(entry: JournalEntry, now: Long): RecoveryNotice? {
        if (!entry.isOpen) return null

        val attempted = entry.completed + entry.failed
        val nothingAttempted = attempted == 0
        val allAttempted = entry.total > 0 && attempted >= entry.total
        val uncertain = entry.unaccounted > 0

        val kind = when {
            nothingAttempted -> RecoveryKind.NOT_STARTED
            uncertain -> RecoveryKind.INTERRUPTED
            else -> RecoveryKind.UNFINISHED
        }

        val choices = buildList {
            // Repeating is only safe for work that can run twice without harm,
            // and only when there is something left to do.
            if (entry.repeat != null && !allAttempted) add(RecoveryChoice.TRY_AGAIN)
            if (entry.completed > 0) add(RecoveryChoice.KEEP_PARTIAL)
            add(RecoveryChoice.DISMISS)
        }

        return RecoveryNotice(
            entryId = entry.id,
            kind = kind,
            facts = RecoveryFacts(
                operation = entry.operation,
                source = entry.source,
                destination = entry.destination,
                startedAt = entry.startedAt,
                now = now,
                total = entry.total,
                completed = entry.completed,
                failed = entry.failed,
                unaccounted = entry.unaccounted,
                allAttempted = allAttempted,
                nothingAttempted = nothingAttempted,
                uncertain = uncertain,
            ),
            choices = choices,
        )
    }

}
