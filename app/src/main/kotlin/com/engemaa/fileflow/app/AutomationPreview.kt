package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.automation.AutomationExplainer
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
        // Not a folder, or not allowed: both throw, because an empty answer would
        // read as "the folder holds nothing" and the rule would look like it worked.
        if (!directory.isDirectory) throw java.io.IOException("not a folder")
        if (!directory.canRead()) throw java.io.IOException("not allowed to read it")
        val listed = directory.listFiles()
            ?: throw java.io.IOException("the folder could not be listed")
        return listed.map { entry ->
            AutomationFile(
                id = entry.absolutePath,
                name = entry.name,
                folderPath = folder,
                isDirectory = entry.isDirectory,
                size = if (entry.isDirectory) 0L else entry.length(),
                modifiedAt = entry.lastModified().takeIf { it > 0L },
            )
        }
    }
}

/** What a rule would do right now, worked out without touching a single file. */
internal data class PreviewResult(
    val matched: List<AutomationFile> = emptyList(),
    /** Why each matched file matched, in the same order. */
    val reasons: List<String> = emptyList(),
    val looked: Int = 0,
    val truncated: Boolean = false,
    val problem: String? = null,
    /** Folders the preview was not allowed to look inside. */
    val unreadable: List<String> = emptyList(),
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
            reasons = matched.map { file -> AutomationExplainer.reason(rule, file) },
            looked = scan.files.size,
            truncated = scan.truncated,
            unreadable = scan.unreadable,
        )
    } catch (error: Exception) {
        PreviewResult(problem = "The folders could not be read: " + error.message.orEmpty())
    }
}
