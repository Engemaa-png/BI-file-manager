package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "More than N files", answered without counting a whole folder.
 *
 * The walk is given a limit one past the number, so a folder of a hundred thousand files
 * answers as quickly as one of ten: the question is only whether it is over.
 */
class AutomationFileCountTest {

    private val downloads = "/storage/emulated/0/Download"

    private fun rule() = AutomationRule(
        id = "rule-1",
        name = "Too many",
        folders = listOf(downloads),
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk")))),
        actions = listOf(Actions.moveToBin()),
        trigger = AutomationTrigger.OnFileCount(5),
    )

    /** A folder holding [count] files, each listed once. */
    private fun source(count: Int): FolderSource = object : FolderSource {
        override fun list(folder: String): List<AutomationFile> =
            if (folder != downloads) {
                emptyList()
            } else {
                (1..count).map { index ->
                    AutomationFile(id = downloads + "/f" + index, name = "f" + index, folderPath = downloads)
                }
            }
    }

    @Test
    fun `exactly the number is not over it`() {
        assertFalse(AutomationScan.moreThan(rule(), source(5), 5))
        assertFalse(AutomationScan.moreThan(rule(), source(0), 5))
    }

    @Test
    fun `one past the number is over it`() {
        assertTrue(AutomationScan.moreThan(rule(), source(6), 5))
        assertTrue(AutomationScan.moreThan(rule(), source(5000), 5))
    }

    @Test
    fun `a threshold of zero or less still means one file`() {
        assertFalse(AutomationScan.moreThan(rule(), source(1), 0))
        assertTrue(AutomationScan.moreThan(rule(), source(2), 0))
    }
}
