package com.engemaa.fileflow.feature.browser.dialogs

/**
 * What is directly inside one folder of an archive.
 *
 * Looking inside a compressed file used to give one flat list of every path in
 * it, which is not how a folder reads. The rows are now the folder he is standing
 * in: its folders first, then its files, the way the file list does it.
 */
data class ArchiveFolder(
    val folders: List<String>,
    val files: List<PreviewEntry>,
) {
    val isEmpty: Boolean get() = folders.isEmpty() && files.isEmpty()
}

object ArchiveBrowse {

    /** The row name of one entry, without the path above it. */
    fun nameOf(path: String): String = path.trimEnd('/').substringAfterLast('/')

    /**
     * The folders and files directly under [folder].
     *
     * [folder] is a path inside the archive with no leading or trailing slash, and
     * an empty string is the archive's own top. An entry deeper than one level down
     * is not shown here: it belongs to the folder on the way to it.
     */
    fun at(entries: List<PreviewEntry>, folder: String): ArchiveFolder {
        val prefix = if (folder.isEmpty()) "" else folder.trimEnd('/') + "/"
        val folders = LinkedHashSet<String>()
        val files = mutableListOf<PreviewEntry>()
        entries.forEach { entry ->
            val path = entry.path.trimStart('/')
            if (prefix.isNotEmpty() && !path.startsWith(prefix)) return@forEach
            val rest = path.removePrefix(prefix)
            if (rest.isEmpty()) return@forEach
            val slash = rest.indexOf('/')
            when {
                // A folder row of its own, or a file whose path goes deeper: either way the
                // first name is a folder here.
                entry.isDirectory && slash < 0 -> folders += rest
                slash >= 0 -> folders += rest.substring(0, slash)
                else -> files += entry
            }
        }
        return ArchiveFolder(
            folders = folders.sortedBy { it.lowercase() },
            files = files.sortedBy { nameOf(it.path).lowercase() },
        )
    }

    /** The folder above [folder], or the archive's top when it is already there. */
    fun parentOf(folder: String): String {
        val trimmed = folder.trim('/')
        if (trimmed.isEmpty()) return ""
        val cut = trimmed.lastIndexOf('/')
        return if (cut < 0) "" else trimmed.substring(0, cut)
    }

    /** The trail from the archive's top down to [folder], for the line above the rows. */
    fun trail(folder: String): List<String> {
        val trimmed = folder.trim('/')
        if (trimmed.isEmpty()) return emptyList()
        return trimmed.split('/').filter { it.isNotEmpty() }
    }
}
