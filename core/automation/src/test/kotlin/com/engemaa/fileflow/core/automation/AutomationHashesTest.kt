package com.engemaa.fileflow.core.automation

import java.time.Instant
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.read

/**
 * Filling in contents only where it can change the answer.
 *
 * Reading every file to hash it would make a cheap rule slow, so the hash is worked
 * out only for the files whose other conditions already hold. These tests are about
 * that shortlist, and about a file nobody read never matching a contents condition.
 */
class AutomationHashesTest {

    private val now: Instant = Instant.parse("2026-12-13T00:00:00Z")
    private val downloads = "/storage/emulated/0/Download"
    private val wanted = "a".repeat(64)

    private fun rule(conditions: List<Condition>) = AutomationRule(
        id = "rule-1",
        name = "Same contents",
        folders = listOf(downloads),
        blocks = listOf(ConditionBlock(conditions)),
        actions = listOf(Actions.moveToBin()),
    )

    private fun file(name: String, size: Long = 100L) = AutomationFile(
        id = "id-" + name,
        name = name,
        folderPath = downloads,
        size = size,
        modifiedAt = now.minus(1, ChronoUnit.DAYS).toEpochMilli(),
    )

    @Test
    fun `a contents condition matches only the file whose contents match`() {
        val rule = rule(listOf(Condition.Hash(wanted)))
        val matching = file("same.bin")
        val other = file("other.bin")
        val hashes = mapOf(matching.id to wanted, other.id to "b".repeat(64))

        val filled = AutomationHashes.fill(rule, listOf(matching, other), now) { hashes[it.id] }
        val matched = filled.filter { AutomationMatcher.matches(rule, it, now) }

        assertEquals(1, matched.size)
        assertEquals("same.bin", matched.first().name)
    }

    @Test
    fun `a file nobody read is never matched by a contents condition`() {
        val rule = rule(listOf(Condition.Hash(wanted)))
        val unreadable = file("locked.bin")

        val filled = AutomationHashes.fill(rule, listOf(unreadable), now) { null }
        assertNull(filled.first().contentHash)
        assertFalse(AutomationMatcher.matches(rule, filled.first(), now))
    }

    @Test
    fun `only files the rest of the rule lets through are hashed`() {
        val rule = rule(listOf(Condition.Extension(TextComparison.IS, "apk"), Condition.Hash(wanted)))
        val candidate = file("install.apk")
        val ruledOut = file("notes.txt")
        val asked = mutableListOf<String>()

        val filled = AutomationHashes.fill(rule, listOf(candidate, ruledOut), now) { file ->
            asked.add(file.name)
            wanted
        }

        assertEquals(listOf("install.apk"), asked)
        assertNull(filled.first { it.name == "notes.txt" }.contentHash)
        assertEquals(wanted, filled.first { it.name == "install.apk" }.contentHash)
    }

    @Test
    fun `a rule with no contents condition leaves the files untouched`() {
        val rule = rule(listOf(Condition.Extension(TextComparison.IS, "apk")))
        assertFalse(AutomationHashes.needed(rule))

        val files = listOf(file("install.apk"), file("notes.txt"))
        val filled = AutomationHashes.fill(rule, files, now) { error("nothing should be hashed") }

        assertEquals(files, filled)
    }
}
