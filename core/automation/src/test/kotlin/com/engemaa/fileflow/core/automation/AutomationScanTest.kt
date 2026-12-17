package com.engemaa.fileflow.core.automation

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.read

class AutomationScanTest {

    private val now: Instant = Instant.parse("2026-12-13T00:00:00Z")
    private val downloads = "/storage/emulated/0/Download"

    /** A folder tree written down once, so the tests read as the tree they are. */
    private class Tree(private val folders: Map<String, List<AutomationFile>>) : FolderSource {
        override fun list(folder: String): List<AutomationFile> = folders[folder].orEmpty()
    }

    private fun file(name: String, folder: String, size: Long = 10L) = AutomationFile(
        id = folder + "/" + name,
        name = name,
        folderPath = folder,
        size = size,
        modifiedAt = now.toEpochMilli(),
    )

    private fun folder(name: String, parent: String) = AutomationFile(
        id = parent + "/" + name,
        name = name,
        folderPath = parent,
        isDirectory = true,
    )

    private fun rule(
        folders: List<String> = listOf(downloads),
        includeSubfolders: Boolean = true,
        conditions: List<Condition> = listOf(Condition.Extension(TextComparison.IS, "zip")),
    ) = AutomationRule(
        id = "r",
        name = "Scan",
        folders = folders,
        includeSubfolders = includeSubfolders,
        blocks = listOf(ConditionBlock(conditions)),
        actions = listOf(Actions.moveToBin()),
    )

    private val tree = Tree(
        mapOf(
            downloads to listOf(
                file("a.zip", downloads),
                file("b.txt", downloads),
                folder("Inner", downloads),
            ),
            downloads + "/Inner" to listOf(
                file("c.zip", downloads + "/Inner"),
                folder("Deeper", downloads + "/Inner"),
            ),
            downloads + "/Inner/Deeper" to listOf(file("d.zip", downloads + "/Inner/Deeper")),
        ),
    )

    @Test
    fun `the walk finds files in the folder and in subfolders`() {
        val scan = AutomationScan.collect(rule(), tree)
        assertEquals(listOf("a.zip", "b.txt", "c.zip", "d.zip"), scan.files.map { it.name })
        assertFalse(scan.truncated)
    }

    @Test
    fun `without subfolders only the folder itself is read`() {
        val scan = AutomationScan.collect(rule(includeSubfolders = false), tree)
        assertEquals(listOf("a.zip", "b.txt"), scan.files.map { it.name })
    }

    @Test
    fun `a depth limit stops the walk and does not pretend it finished`() {
        val scan = AutomationScan.collect(rule(), tree, ScanLimits(maxDepth = 1))
        assertEquals(listOf("a.zip", "b.txt", "c.zip"), scan.files.map { it.name })
    }

    @Test
    fun `a file limit marks the result as cut short`() {
        val scan = AutomationScan.collect(rule(), tree, ScanLimits(maxFiles = 2))
        assertTrue(scan.truncated)
        assertEquals(2, scan.files.size)
    }

    @Test
    fun `folders are never returned as files to act on`() {
        val scan = AutomationScan.collect(rule(conditions = listOf(Condition.Size(NumberComparison.GREATER, -1L))), tree)
        assertTrue(scan.files.none { it.isDirectory })
    }

    @Test
    fun `a folder that cannot be read is skipped rather than failing the walk`() {
        val broken = object : FolderSource {
            override fun list(folder: String): List<AutomationFile> =
                if (folder == downloads) throw IllegalStateException("no access") else emptyList()
        }
        val scan = AutomationScan.collect(rule(), broken)
        assertTrue(scan.files.isEmpty())
        assertEquals(1, scan.foldersVisited)
    }

    @Test
    fun `matching walks first and then asks the conditions`() {
        val (scan, matched) = AutomationScan.matching(rule(), tree, now = now)
        assertEquals(4, scan.files.size)
        assertEquals(listOf("a.zip", "c.zip", "d.zip"), matched.map { it.name })
    }

    @Test
    fun `two folders that are the same path are walked once`() {
        val scan = AutomationScan.collect(rule(folders = listOf(downloads, downloads + "/")), tree)
        assertEquals(4, scan.files.size)
        assertEquals(3, scan.foldersVisited)
    }
}

class OverlappingFoldersTest {

    private val outer = "/storage/emulated/0/Download"
    private val inner = outer + "/Inner"

    private class Tree(private val folders: Map<String, List<AutomationFile>>) : FolderSource {
        override fun list(folder: String): List<AutomationFile> = folders[folder].orEmpty()
    }

    private val file = AutomationFile(
        id = inner + "/a.zip",
        name = "a.zip",
        folderPath = inner,
        size = 10L,
        modifiedAt = 1L,
    )

    private val tree = Tree(
        mapOf(
            outer to listOf(
                AutomationFile(
                    id = inner,
                    name = "Inner",
                    folderPath = outer,
                    isDirectory = true,
                ),
            ),
            inner to listOf(file),
        ),
    )

    private val rule = AutomationRule(
        id = "r",
        name = "Overlap",
        folders = listOf(outer, inner),
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "zip")))),
        actions = listOf(Actions.moveToBin()),
    )

    @Test
    fun `a file reached through two watched folders is listed once`() {
        val scan = AutomationScan.collect(rule, tree)
        assertEquals(listOf("a.zip"), scan.files.map { it.name })
    }
}

/** Appended: a folder the walk is not allowed to read is named, not treated as empty. */
class AutomationScanUnreadableTest {

    @Test
    fun `a folder that cannot be read is reported while the rest is still walked`() {
        val open = AutomationFile(id = "/a", name = "a", folderPath = "/", isDirectory = true)
        val source = object : FolderSource {
            override fun list(folder: String): List<AutomationFile> = when (folder) {
                "/closed" -> throw java.io.IOException("not allowed")
                "/open" -> listOf(
                    AutomationFile(id = "/open/a.txt", name = "a.txt", folderPath = "/open"),
                )
                else -> emptyList()
            }
        }
        val rule = AutomationRule(
            id = "rule-1",
            name = "Tidy",
            folders = listOf("/open", "/closed"),
            blocks = listOf(
                ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "txt"))),
            ),
            actions = listOf(Actions.notify()),
        )
        val result = AutomationScan.collect(rule, source)
        assertEquals(listOf("/closed"), result.unreadable)
        assertEquals(listOf("a.txt"), result.files.map { it.name })
        assertTrue(open.isDirectory)
    }
}
