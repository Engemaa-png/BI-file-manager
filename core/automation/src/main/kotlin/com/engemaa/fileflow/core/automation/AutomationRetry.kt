package com.engemaa.fileflow.core.automation

/**
 * A second attempt at something the storage refused once.
 *
 * A phone's storage refuses work for two very different reasons. One is a
 * decision: the name is taken, the folder is not there, the file is not ours to
 * touch. Trying again is pointless and, worse, would make the app look like it was
 * doing something. The other is the storage being busy, or a card being written to
 * by something else for a moment, which often works on the next attempt.
 *
 * Only the second kind is retried, so a retry is never a loop: an attempt count
 * with a small pause, and after that the refusal is reported as it was. Nothing
 * here decides what is temporary; the caller does, by passing in the work that may
 * be attempted again.
 */
data class RetryPolicy(
    val attempts: Int = 2,
    val pauseMillis: Long = 100L,
) {
    init {
        require(attempts >= 1) { "A retry policy has to allow one attempt." }
    }

    companion object {
        /** What the app uses: one more try, and a pause long enough for a busy card. */
        val DEFAULT = RetryPolicy()

        /** For a test, or for work that must not be tried twice. */
        val ONCE = RetryPolicy(attempts = 1, pauseMillis = 0L)
    }
}

/** What came of an attempt: the result, and how many tries it took. */
data class Attempted<T>(val result: T, val attempts: Int)

/**
 * Runs [block] until [succeeded] says yes, or the policy runs out.
 *
 * [beforeRetry] is where a half-made thing is cleaned up: a copy that stopped
 * partway leaves a file that would be added to by the next attempt, and a retry
 * that appends to a partial file is worse than no retry at all.
 */
inline fun <T> RetryPolicy.attempt(
    block: () -> T,
    succeeded: (T) -> Boolean,
    beforeRetry: () -> Unit = {},
): Attempted<T> {
    var result = block()
    var tries = 1
    while (!succeeded(result) && tries < attempts) {
        beforeRetry()
        if (pauseMillis > 0) Thread.sleep(pauseMillis)
        result = block()
        tries++
    }
    return Attempted(result, tries)
}
