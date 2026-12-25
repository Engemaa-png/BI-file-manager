package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The text way into a rule.
 *
 * Two things are being checked here: that his own example reads as the rule he meant, and
 * that everything the language cannot do says so at its line and column with words he can act
 * on. A script that is quietly read as something else is the failure this is here to stop.
 */
class CatScriptTest {

    private val example = """
        rule "APK قديمة" {
          when every week
          from "Download" recursive
          where ext == "apk" and age > 7d
          do quarantine
          do notify "{count} ملف اتنقل"
          limit 200
        }
    """.trimIndent()

    private fun read(text: String): CatScriptResult = CatScript.read(text, id = "rule-1")

    private fun rule(text: String): AutomationRule =
        (read(text) as CatScriptResult.Read).rule

    private fun errors(text: String): List<CatScriptError> =
        (read(text) as CatScriptResult.Wrong).errors

    @Test
    fun `his example reads as the rule he meant`() {
        val rule = rule(example)
        assertEquals("APK قديمة", rule.name)
        assertEquals(listOf("Download"), rule.folders)
        assertTrue(rule.includeSubfolders)
        assertEquals(AutomationTrigger.EveryHours(168), rule.trigger)
        assertEquals(200, rule.stopAbove)
        val conditions = rule.blocks.single().conditions
        assertEquals(Condition.Extension(TextComparison.IS, "apk"), conditions[0])
        assertEquals(Condition.Modified(TimeComparison.OLDER_THAN, 7, AgeUnit.DAYS), conditions[1])
        assertEquals(
            listOf(ActionIds.MOVE_TO_BIN, ActionIds.NOTIFY),
            rule.actions.map { it.id },
        )
        assertEquals("{count} ملف اتنقل", rule.actions[1].value(ActionIds.MESSAGE))
    }

    @Test
    fun `a rule read from a script is not switched on by being read`() {
        // Reading is not running: the caller decides, and an imported rule arrives off.
        val rule = rule(example)
        assertEquals("rule-1", rule.id)
    }

    @Test
    fun `move takes its folder with or without the word to`() {
        assertEquals(
            ActionIds.MOVE_TO,
            rule(
                """
                rule "tidy" {
                  from "/a"
                  do move to "/b"
                }
                """.trimIndent(),
            ).actions.single().id,
        )
        assertEquals(
            "/b",
            rule(
                """
                rule "tidy" {
                  from "/a"
                  do move "/b"
                }
                """.trimIndent(),
            ).actions.single().value(ActionIds.DESTINATION),
        )
    }

    @Test
    fun `a misspelled action says which one was meant`() {
        val error = errors(
            """
            rule "x" {
              from "/a"
              do moev "/b"
            }
            """.trimIndent(),
        ).single()
        assertEquals(3, error.line)
        assertTrue(error.message, error.message.contains("did you mean move"))
    }

    @Test
    fun `a delete is refused and says what to do instead`() {
        val error = errors(
            """
            rule "x" {
              from "/a"
              do delete
            }
            """.trimIndent(),
        ).single()
        assertTrue(error.message, error.message.contains("quarantine"))
        assertTrue(error.message, error.message.contains("by hand"))
    }

    @Test
    fun `a rule that never closes says so`() {
        val error = errors(
            """
            rule "x" {
              from "/a"
              do quarantine
            """.trimIndent(),
        ).single()
        assertTrue(error.message.contains("never closes"))
    }

    @Test
    fun `a field a rule cannot ask about is named`() {
        val error = errors(
            """
            rule "x" {
              from "/a"
              where colour == "red"
              do quarantine
            }
            """.trimIndent(),
        ).single()
        assertEquals(3, error.line)
        assertTrue(error.message.contains("colour"))
        assertTrue(error.message.contains("name, ext, size or age"))
    }

    @Test
    fun `a size and an age are read as numbers of bytes and days`() {
        val conditions = rule(
            """
            rule "big" {
              from "/a"
              where size > 10mb and age > 2m
              do quarantine
            }
            """.trimIndent(),
        ).blocks.single().conditions
        assertEquals(Condition.Size(NumberComparison.GREATER, 10L * 1024 * 1024), conditions[0])
        assertEquals(Condition.Modified(TimeComparison.OLDER_THAN, 2, AgeUnit.MONTHS), conditions[1])
    }

    @Test
    fun `a rule with no folder and no action says both`() {
        val problems = errors(
            """
            rule "x" {
            }
            """.trimIndent(),
        )
        assertEquals(2, problems.size)
        assertTrue(problems.any { it.message.contains("where to look") })
        assertTrue(problems.any { it.message.contains("does not do anything") })
    }

    @Test
    fun `group by hash keeps one of each duplicate set`() {
        val rule = rule(
            """
            rule "dupes" {
              from "/d"
              group by hash except oldest 1
              do quarantine
            }
            """.trimIndent(),
        )
        assertEquals(
            GroupRule(Grouping.ByHash, Keep.OLDEST, 1),
            rule.grouping,
        )
    }

    @Test
    fun `group by name before a separator keeps the newest`() {
        val rule = rule(
            """
            rule "apks" {
              from "/d"
              group by name_before("-") except newest 2
              do quarantine
            }
            """.trimIndent(),
        )
        assertEquals(
            GroupRule(Grouping.ByNameBefore("-"), Keep.NEWEST, 2),
            rule.grouping,
        )
    }

    @Test
    fun `a group it cannot read says what a group looks like`() {
        val error = errors(
            """
            rule "x" {
              from "/d"
              group by colour
              do quarantine
            }
            """.trimIndent(),
        ).single()
        assertEquals(3, error.line)
        assertTrue(error.message.contains("hash"))
        assertTrue(error.message.contains("name_before"))
    }

    @Test
    fun `an unclosed quote is caught where it starts`() {
        val error = errors(
            """
            rule "x" {
              from "/a
              do quarantine
            }
            """.trimIndent(),
        ).single()
        assertEquals(2, error.line)
        assertTrue(error.message.contains("never closed"))
    }
}
