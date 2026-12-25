package com.engemaa.fileflow.core.automation

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The queue that stands where a permanent delete used to.
 *
 * His three answers are the three tests that matter: everything waiting is shown when he opens
 * the app, a rejection is remembered so the rule stops proposing it, and "not sure" leaves the
 * file alone rather than deciding for him.
 */
class DeleteQueueTest {

    private val now = Instant.parse("2026-12-25T00:00:00Z")

    private fun file(name: String, folder: String = "/storage/emulated/0/Download") = AutomationFile(
        id = folder + "/" + name,
        name = name,
        folderPath = folder,
        size = 10,
        modifiedAt = now.minusSeconds(30L * 24 * 3600).toEpochMilli(),
    )

    private fun rule(action: String = ActionIds.DELETE) = AutomationRule(
        id = "r1",
        name = "Old APKs",
        folders = listOf("/storage/emulated/0/Download"),
        blocks = listOf(
            ConditionBlock(
                listOf(
                    Condition.Extension(TextComparison.IS, "apk"),
                    Condition.Modified(TimeComparison.OLDER_THAN, 7, AgeUnit.DAYS),
                ),
            ),
        ),
        actions = listOf(AutomationAction(action)),
    )

    private fun planFor(vararg names: String): AutomationPlan =
        AutomationPlanner.plan(rule(), names.map { file(it) }, now)

    @Test
    fun `what a rule wants deleted waits in the queue with its reason`() {
        val queue = DeleteQueue.withPlan(emptyList(), planFor("old.apk"), rule(), "apk older than 7 days")
        assertEquals(1, queue.size)
        assertEquals(QueueState.WAITING, queue.first().state)
        assertEquals("Old APKs", queue.first().ruleName)
        assertEquals("apk older than 7 days", queue.first().reason)
        assertEquals(1, DeleteQueue.asking(queue).size)
    }

    @Test
    fun `a rule that does not delete adds nothing`() {
        val plan = AutomationPlanner.plan(
            rule(action = ActionIds.MOVE_TO_BIN),
            listOf(file("old.apk")),
            now,
        )
        assertTrue(DeleteQueue.withPlan(emptyList(), plan, rule(), "why").isEmpty())
    }

    @Test
    fun `the same file is not queued twice`() {
        val once = DeleteQueue.withPlan(emptyList(), planFor("old.apk"), rule(), "why")
        val twice = DeleteQueue.withPlan(once, planFor("old.apk"), rule(), "why")
        assertEquals(1, twice.size)
    }

    @Test
    fun `a rejection is remembered and the rule stops proposing it`() {
        val queue = DeleteQueue.withPlan(emptyList(), planFor("old.apk"), rule(), "why")
        val refused = DeleteQueue.withState(queue, queue.first().id, QueueState.REJECTED)
        val remembered = DeleteQueue.rejections(refused)
        val again = DeleteQueue.withPlan(refused, planFor("old.apk"), rule(), "why", remembered)
        assertEquals("nothing new is proposed", 1, again.size)
        assertEquals(QueueState.REJECTED, again.first().state)
    }

    @Test
    fun `not sure keeps the file and keeps asking`() {
        val queue = DeleteQueue.withPlan(emptyList(), planFor("old.apk"), rule(), "why")
        val unsure = DeleteQueue.withState(queue, queue.first().id, QueueState.NOT_SURE)
        assertEquals(1, DeleteQueue.asking(unsure).size)
        assertTrue("nothing was approved", DeleteQueue.approved(unsure).isEmpty())
    }

    @Test
    fun `several at once is the same as one at a time`() {
        val queue = DeleteQueue.withPlan(
            emptyList(),
            planFor("a.apk", "b.apk", "c.apk"),
            rule(),
            "why",
        )
        val ids = queue.take(2).map { it.id }.toSet()
        val approved = DeleteQueue.withState(queue, ids, QueueState.APPROVED)
        assertEquals(2, DeleteQueue.approved(approved).size)
        assertEquals(1, DeleteQueue.asking(approved).size)
        assertEquals("clearing takes only what went", 1, DeleteQueue.without(approved, ids).size)
    }
}
