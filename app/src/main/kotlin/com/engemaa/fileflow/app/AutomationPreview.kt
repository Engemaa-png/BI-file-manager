package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.automation.AutomationFile
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationScan
import com.engemaa.fileflow.core.automation.FolderSource
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The real folders behind a rule, read as files. */
internal class FileFolderSource : FolderSource {

    override fun list(folder: String): List<AutomationFile> {
        val directory = File(folder)
        if (!directory.isDirectory || !directory.canRead()) return emptyList()
        return directory.listFiles()?.map { entry ->
            AutomationFile(
                id = entry.absolutePath,
                name = entry.name,
                folderPath = folder,
                isDirectory = entry.isDirectory,
                size = if (entry.isDirectory) 0L else entry.length(),
                modifiedAt = entry.lastModified().takeIf { it > 0L },
            )
        }.orEmpty()
    }
}

/** What a rule would do right now, worked out without touching a single file. */
internal data class PreviewResult(
    val matched: List<AutomationFile> = emptyList(),
    val looked: Int = 0,
    val truncated: Boolean = false,
    val problem: String? = null,
)

/**
 * The preview.
 *
 * It walks and matches and stops there: nothing is moved, copied, renamed or
 * deleted, and no hash is recorded. This is the button that has to exist before a
 * rule with a delete in it is worth running, so it is deliberately the cheapest
 * thing to press.
 */
internal suspend fun previewRule(rule: AutomationRule): PreviewResult = withContext(Dispatchers.IO) {
    try {
        val (scan, matched) = AutomationScan.matching(rule, FileFolderSource())
        PreviewResult(
            matched = matched,
            looked = scan.files.size,
            truncated = scan.truncated,
        )
    } catch (error: Exception) {
        PreviewResult(problem = "The folders could not be read: " + error.message.orEmpty())
    }
}
