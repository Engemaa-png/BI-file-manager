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
data class RecoveryNotice(
    val entryId: String,
    val title: String,
    val detail: String,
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

        val title = when {
            nothingAttempted -> entry.operation + " did not start"
            uncertain -> entry.operation + " was interrupted"
            else -> entry.operation + " did not finish"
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
            title = title,
            detail = detailFor(entry, now, nothingAttempted, allAttempted, uncertain),
            choices = choices,
        )
    }

    private fun detailFor(
        entry: JournalEntry,
        now: Long,
        nothingAttempted: Boolean,
        allAttempted: Boolean,
        uncertain: Boolean,
    ): String {
        val where = entry.destination?.let { " into " + it } ?: ""
        val head = entry.operation + " of " + entry.source + where
        val whenItHappened = "It started " + whenPhrase(entry.startedAt, now) + "."

        val counts = when {
            nothingAttempted ->
                "Nothing had been changed yet, so nothing is half done."

            uncertain ->
                entry.completed.toString() + " of " + entry.total +
                    " items finished and " + entry.unaccounted +
                    " are not accounted for. The app cannot prove whether the last one " +
                    "landed, so treat those as unknown rather than done."

            allAttempted && entry.failed > 0 ->
                entry.completed.toString() + " of " + entry.total + " items finished and " +
                    entry.failed + " failed."

            else ->
                entry.completed.toString() + " of " + entry.total + " items finished."
        }

        val tail = if (allAttempted && entry.failed == 0) {
            "Nothing is left to do."
        } else if (entry.failed > 0) {
            "Finished items were kept; the ones that failed are still as they were."
        } else {
            "The rest of the work was not done."
        }

        return listOf(head + ".", whenItHappened, counts, tail).joinToString(" ")
    }

    private fun whenPhrase(startedAt: Long, now: Long): String {
        val age = (now - startedAt).coerceAtLeast(0)
        return when {
            age < RECENT_MS -> "a moment ago"
            age < 60 * RECENT_MS -> (age / RECENT_MS).toString() + " minutes ago"
            age < 24 * 60 * RECENT_MS -> (age / (60 * RECENT_MS)).toString() + " hours ago"
            else -> (age / (24 * 60 * RECENT_MS)).toString() + " days ago"
        }
    }
}
