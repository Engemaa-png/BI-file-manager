package com.engemaa.fileflow.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBackupTest {

    private val file = JSONObject().apply {
        put("format", AppBackup.FORMAT)
        put("writtenAt", 1_800_000_000_000L)
        put("app", "com.filemanager.catfe.debug")
        put("secrets", false)
        put(
            "saved",
            JSONObject().apply {
                put(
                    "automation-rules",
                    JSONObject().put(
                        "rules",
                        """[{"id":"a","name":"One"},{"id":"b","name":"Two"}]""",
                    ),
                )
                put("bin-policy", JSONObject().put("enabled", true).put("retention-days", 30))
            },
        )
    }.toString(2)

    @Test
    fun `it says what it holds in words a person can read`() {
        val said = AppBackup.describe(file)
        assertTrue(said.contains("Automation rules"))
        assertTrue(said.contains("Bin settings"))
        assertTrue(said.contains("no passwords or keys"))
    }

    @Test
    fun `it counts the rules rather than claiming some`() {
        assertEquals(2, AppBackup.rules(file))
    }

    @Test
    fun `a file from a later version is refused rather than half read`() {
        val future = JSONObject(file).put("format", 99).toString()
        assertEquals("That file is not a backup this app can read.", AppBackup.describe(future))
        assertTrue(AppBackup.labels(future).isEmpty())
        assertTrue(AppBackup.entries(future).isEmpty())
    }

    @Test
    fun `something that is not a backup is refused`() {
        assertEquals("That is not a backup file.", AppBackup.describe("hello"))
        assertTrue(AppBackup.labels("hello").isEmpty())
        assertEquals(0, AppBackup.rules("hello"))
    }

    @Test
    fun `a boolean and a number come back as themselves`() {
        val values = AppBackup.entries(file)["bin-policy"]!!
        assertEquals(true, values["enabled"])
        assertEquals(30, values["retention-days"])
    }

    @Test
    fun `only the parts this app knows are read back`() {
        val sneaky = JSONObject(file)
        sneaky.getJSONObject("saved").put("sftp-secrets", JSONObject().put("x", "y"))
        assertTrue(AppBackup.entries(sneaky.toString()).keys.none { it == "sftp-secrets" })
    }

    @Test
    fun `a restore says what it put back and asks for a reopen`() {
        val said = AppBackup.RestoreResult(listOf("Automation rules", "Bin settings"), 2, false)
            .describe()
        assertTrue(said.contains("2 parts"))
        assertTrue(said.contains("2 rules"))
        assertTrue(said.contains("Reopen the app"))
    }

    @Test
    fun `a file with nothing in it is refused rather than wiping everything`() {
        val empty = JSONObject().apply {
            put("format", AppBackup.FORMAT)
            put("saved", JSONObject())
        }.toString()
        assertTrue(AppBackup.entries(empty).isEmpty())
        assertTrue(AppBackup.RestoreResult(emptyList(), 0, refused = true).describe().contains("nothing"))
    }
}
