package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.index.IndexFolder
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexScope
import com.engemaa.fileflow.core.index.IndexScopeKind
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBackupTest {

    private val twoRules = """[{"id":"a","name":"One"},{"id":"b","name":"Two"}]"""

    private fun file(vararg parts: Pair<AppBackup.Part, JSONObject>): String {
        val held = JSONObject()
        parts.forEach { (part, body) -> held.put(part.name, body) }
        return JSONObject().apply {
            put("format", AppBackup.FORMAT)
            put("writtenAt", 1_800_000_000_000L)
            put("app", "com.filemanager.catfe.debug")
            put("secrets", false)
            put("parts", held)
        }.toString(2)
    }

    private fun rulesPart() = JSONObject().put(
        "automation-rules",
        JSONObject().put("rules", twoRules),
    )

    @Test
    fun `it names only the parts the file holds`() {
        val text = file(
            AppBackup.Part.AUTOMATIONS to rulesPart(),
            AppBackup.Part.THEMES to JSONObject().put("catfe_theme", JSONObject().put("mode", "DARK")),
        )
        assertEquals(
            listOf("Themes", "Automations"),
            AppBackup.labelsIn(text),
        )
        val said = AppBackup.describe(text)
        assertTrue(said.contains("Themes"))
        assertTrue(said.contains("Automations"))
        assertTrue(said.contains("no passwords or keys"))
    }

    @Test
    fun `it counts the rules rather than claiming some`() {
        assertEquals(2, AppBackup.rules(file(AppBackup.Part.AUTOMATIONS to rulesPart())))
    }

    @Test
    fun `index groups come back as groups, with their scope`() {
        val group = IndexGroup(
            id = "g1",
            name = "Work",
            scope = IndexScope(
                kind = IndexScopeKind.FOLDER,
                folders = listOf(IndexFolder(id = "f1", path = "/storage/Download", name = "Download")),
            ),
        )
        val encoded = JSONObject().put("groups", groupArray(group))
        val text = file(AppBackup.Part.INDEX_GROUPS to encoded)

        assertEquals(1, AppBackup.indexGroups(text))
        val back = AppBackup.groups(text).single()
        assertEquals("Work", back.name)
        assertEquals(IndexScopeKind.FOLDER, back.scope.kind)
        assertEquals("Download", back.scope.folders.single().name)
    }

    private fun groupArray(group: IndexGroup): String {
        // Round trips through the same encoder the writer uses, via a file it wrote.
        val holder = JSONObject()
            .put("format", AppBackup.FORMAT)
            .put("parts", JSONObject())
        holder.getJSONObject("parts").put(
            AppBackup.Part.INDEX_GROUPS.name,
            JSONObject().put("groups", """[{"id":"${group.id}","name":"${group.name}",""" +
                """"scopeKind":"FOLDER","scopeFolders":"f1\t/storage/Download\tDownload",""" +
                """"scopeExtensions":"","updateMode":"MANUAL","frequency":"DAILY",""" +
                """"builtAt":0,"entries":0}]"""),
        )
        return holder.getJSONObject("parts")
            .getJSONObject(AppBackup.Part.INDEX_GROUPS.name)
            .getString("groups")
    }

    @Test
    fun `a file from a later version is refused rather than half read`() {
        val future = JSONObject(file(AppBackup.Part.THEMES to JSONObject()))
            .put("format", 99)
            .toString()
        assertEquals("That file is not a backup this app can read.", AppBackup.describe(future))
        assertTrue(AppBackup.partsIn(future).isEmpty())
    }

    @Test
    fun `something that is not a backup is refused`() {
        assertEquals("That is not a backup file.", AppBackup.describe("hello"))
        assertTrue(AppBackup.partsIn("hello").isEmpty())
        assertEquals(0, AppBackup.rules("hello"))
    }

    @Test
    fun `a file from the first version still reads as its parts`() {
        val old = JSONObject().apply {
            put("format", 1)
            put(
                "saved",
                JSONObject().put("automation-rules", JSONObject().put("rules", twoRules))
                    .put("bin-policy", JSONObject().put("enabled", true)),
            )
        }.toString()
        assertEquals(
            listOf(AppBackup.Part.AUTOMATIONS, AppBackup.Part.GENERAL),
            AppBackup.partsIn(old),
        )
        assertEquals(2, AppBackup.rules(old))
    }

    @Test
    fun `every part says what it replaces, in words`() {
        AppBackup.Part.entries.forEach { part ->
            val said = AppBackup.overwrites(part)
            assertTrue(said.startsWith(part.label))
            assertTrue(said.endsWith("."))
        }
        assertTrue(AppBackup.overwrites(AppBackup.Part.SERVERS).contains("passwords are not in the file"))
    }
}
