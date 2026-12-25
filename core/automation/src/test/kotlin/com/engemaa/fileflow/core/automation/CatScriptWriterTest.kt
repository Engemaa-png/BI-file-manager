package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A rule written back out as a script.
 *
 * The test that matters is the round trip: what the writer says, read back by the reader, has to
 * be the same rule. A writer that produced a script reading back as something else would be
 * worse than no writer at all, because it would look like the rule he made.
 */
class CatScriptWriterTest {

    private fun rule(
        blocks: List<ConditionBlock> = listOf(
            ConditionBlock(
                listOf(
                    Condition.Extension(TextComparison.IS, "apk"),
                    Condition.Modified(TimeComparison.OLDER_THAN, 7, AgeUnit.DAYS),
                ),
            ),
        ),
        actions: List<AutomationAction> = listOf(Actions.moveToBin(), Actions.notify(message = "done")),
        trigger: AutomationTrigger = AutomationTrigger.EveryHours(168),
        grouping: GroupRule? = null,
        stopAbove: Int = 200,
    ) = AutomationRule(
        id = "r",
        name = "Old APKs",
        folders = listOf("/storage/emulated/0/Download"),
        blocks = blocks,
        actions = actions,
        trigger = trigger,
        grouping = grouping,
        stopAbove = stopAbove,
    )

    private fun text(rule: AutomationRule): String =
        (CatScriptWriter.write(rule) as CatScriptWritten.Text).script

    @Test
    fun `a rule the language can say is written and reads back as the same rule`() {
        val original = rule()
        val written = text(original)
        val back = (CatScript.read(written, id = "r") as CatScriptResult.Read).rule
        assertEquals(original.name, back.name)
        assertEquals(original.folders, back.folders)
        assertEquals(original.blocks, back.blocks)
        assertEquals(original.actions.map { it.id }, back.actions.map { it.id })
        assertEquals(original.trigger, back.trigger)
        assertEquals(original.stopAbove, back.stopAbove)
    }

    @Test
    fun `a group survives the round trip`() {
        val original = rule(grouping = GroupRule(Grouping.ByNameBefore("-"), Keep.NEWEST, 2))
        val back = (CatScript.read(text(original), id = "r") as CatScriptResult.Read).rule
        assertEquals(original.grouping, back.grouping)
    }

    @Test
    fun `a size is written in the biggest whole unit`() {
        val written = text(
            rule(
                blocks = listOf(
                    ConditionBlock(listOf(Condition.Size(NumberComparison.GREATER, 10L * 1024 * 1024))),
                ),
            ),
        )
        assertTrue(written, written.contains("size > 10mb"))
    }

    @Test
    fun `a second group of conditions is refused rather than written wrong`() {
        val refused = CatScriptWriter.write(
            rule(
                blocks = listOf(
                    ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk"))),
                    ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "zip"))),
                ),
            ),
        )
        assertTrue(refused is CatScriptWritten.Cannot)
        assertTrue((refused as CatScriptWritten.Cannot).reason.contains("more than one group"))
    }

    @Test
    fun `an inverted block is refused`() {
        val refused = CatScriptWriter.write(
            rule(
                blocks = listOf(
                    ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk")), negate = true),
                ),
            ),
        )
        assertTrue((refused as CatScriptWritten.Cannot).reason.contains("inverted"))
    }

    @Test
    fun `a hash condition is refused`() {
        val refused = CatScriptWriter.write(
            rule(blocks = listOf(ConditionBlock(listOf(Condition.Hash("abc"))))),
        )
        assertTrue((refused as CatScriptWritten.Cannot).reason.contains("contents"))
    }

    @Test
    fun `rebuilding an index group is refused`() {
        val refused = CatScriptWriter.write(
            rule(actions = listOf(Actions.reindexGroup("group-1"))),
        )
        assertTrue((refused as CatScriptWritten.Cannot).reason.contains("index group"))
    }

    @Test
    fun `a time of day is refused`() {
        val refused = CatScriptWriter.write(rule(trigger = AutomationTrigger.AtTime(3, 0)))
        assertTrue((refused as CatScriptWritten.Cannot).reason.contains("time of day"))
    }
}
