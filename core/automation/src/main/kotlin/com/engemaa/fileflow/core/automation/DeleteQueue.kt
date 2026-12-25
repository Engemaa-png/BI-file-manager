package com.engemaa.fileflow.core.automation

/**
 * What a rule wants deleted, waiting for him to say yes.
 *
 * He settled this rather than a permanent delete: a rule adds a file to the queue, and the
 * queue is inside the bin, so the moment he opens the app he can see everything that is about
 * to go and approve it, reject it, or say he is not sure yet.
 *
 * Two things make a queue worth opening. Every line says why it is there - which rule and
 * which condition matched - because a queue without reasons is one he approves blindly. And a
 * rejection is remembered, because a queue that keeps proposing the thing he refused is one he
 * stops opening.
 */
enum class QueueState {
    /** Waiting for him. */
    WAITING,

    /** He said yes, and the file goes when the queue is cleared. */
    APPROVED,

    /** He said no. The rule will not propose this file again. */
    REJECTED,

    /** He did not decide. It stays where it is and comes back to him. */
    NOT_SURE,
}

data class QueuedForDeletion(
    /** Stable across runs: the place and the file, so the same file is not queued twice. */
    val id: String,
    val ruleId: String,
    val ruleName: String,
    /** Why it is here, in the words the screen shows: the condition that matched. */
    val reason: String,
    val file: AutomationFile,
    val state: QueueState = QueueState.WAITING,
    val queuedAt: Long = 0L,
) {
    /** The key a rejection is remembered under: this rule, this file. */
    val rejectionKey: String get() = ruleId + "\u0000" + file.id
}

object DeleteQueue {

    /**
     * The queue after a rule has run, with what it wants deleted added.
     *
     * A file already in the queue keeps the state it has: approving something does not make
     * the next run forget it, and a rejection is honoured by not being added again at all.
     * [rejected] is the memory of what he refused, keyed by [QueuedForDeletion.rejectionKey].
     */
    fun withPlan(
        queue: List<QueuedForDeletion>,
        plan: AutomationPlan,
        rule: AutomationRule,
        reason: String,
        rejected: Set<String> = emptySet(),
        now: Long = System.currentTimeMillis(),
    ): List<QueuedForDeletion> {
        val waiting = queue.associateBy { it.id }.toMutableMap()
        plan.steps
            .filter { it.action == ActionIds.DELETE }
            .forEach { step ->
                val entry = QueuedForDeletion(
                    id = rule.id + "\u0000" + step.file.id,
                    ruleId = rule.id,
                    ruleName = rule.name,
                    reason = reason.ifEmpty { step.reason },
                    file = step.file,
                    queuedAt = now,
                )
                // Already waiting, approved or unsure: leave it as it is. Refused: never again.
                if (entry.id in waiting) return@forEach
                if (entry.rejectionKey in rejected) return@forEach
                waiting[entry.id] = entry
            }
        return waiting.values.sortedBy { it.queuedAt }
    }

    /** The queue with one file's state changed. */
    fun withState(
        queue: List<QueuedForDeletion>,
        id: String,
        state: QueueState,
    ): List<QueuedForDeletion> = queue.map { if (it.id == id) it.copy(state = state) else it }

    /** The queue with the states of several files changed at once, which is what he asked for. */
    fun withState(
        queue: List<QueuedForDeletion>,
        ids: Set<String>,
        state: QueueState,
    ): List<QueuedForDeletion> = queue.map { if (it.id in ids) it.copy(state = state) else it }

    /** Everything he approved, which is what a clear actually removes. */
    fun approved(queue: List<QueuedForDeletion>): List<QueuedForDeletion> =
        queue.filter { it.state == QueueState.APPROVED }

    /** What the queue is still asking him about: the waiting ones and the ones he was unsure of. */
    fun asking(queue: List<QueuedForDeletion>): List<QueuedForDeletion> =
        queue.filter { it.state == QueueState.WAITING || it.state == QueueState.NOT_SURE }

    /** The memory of refusals, so the next run can skip them. */
    fun rejections(queue: List<QueuedForDeletion>): Set<String> =
        queue.filter { it.state == QueueState.REJECTED }.map { it.rejectionKey }.toSet()

    /** The queue without the entries that were cleared. */
    fun without(queue: List<QueuedForDeletion>, ids: Set<String>): List<QueuedForDeletion> =
        queue.filterNot { it.id in ids }
}
