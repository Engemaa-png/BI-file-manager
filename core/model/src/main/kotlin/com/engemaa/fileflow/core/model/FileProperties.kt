package com.engemaa.fileflow.core.model

/**
 * What the details sheet shows for one item, already worded for a person.
 *
 * Built here rather than in the screen, so the wording can be tested without
 * Android and every provider describes an item the same way.
 */
data class FileProperties(
    val name: String,
    val kind: String,
    val sizeLabel: String,
    val modifiedLabel: String?,
    val location: String,
    val mimeLabel: String?,
    val readable: Boolean,
    val writable: Boolean,
    /** What a folder holds, once the walk that counts it has finished. */
    val contentsLabel: String? = null,
)

object FilePropertyBuilder {

    /**
     * @param location the folder path as the user sees it, such as "Internal storage / Download"
     * @param modifiedFormatter turns a timestamp into the date wording the app uses
     */
    fun describe(
        file: StorageFile,
        location: String,
        capabilities: ProviderCapabilities,
        modifiedFormatter: (Long) -> String,
        contentsLabel: String? = null,
    ): FileProperties = FileProperties(
        name = file.name,
        kind = kindOf(file),
        sizeLabel = if (file.isDirectory) "Folder" else formatSize(file.size).ifEmpty { "Unknown" },
        modifiedLabel = file.modifiedAt?.let(modifiedFormatter),
        location = location,
        mimeLabel = file.mimeType?.takeIf { it.isNotBlank() && it != "application/octet-stream" },
        readable = capabilities.canRead,
        writable = capabilities.canWrite,
        contentsLabel = contentsLabel,
    )

    /**
     * The wording for what a folder holds.
     *
     * Counts are worded rather than dumped as numbers with no noun, and a partial
     * walk says so: "at least" is the honest word for a figure that stopped early.
     */
    fun contentsLabel(bytes: Long, files: Int, folders: Int, truncated: Boolean): String {
        val prefix = if (truncated) "At least " else ""
        val items = if (files == 1) "1 file" else files.toString() + " files"
        val subfolders = if (folders == 1) "1 folder" else folders.toString() + " folders"
        return prefix + items + " in " + subfolders + ", " + formatSize(bytes)
    }

    fun kindOf(file: StorageFile): String {
        if (file.isDirectory) return "Folder"
        val extension = file.extension.uppercase()
        return if (extension.isEmpty()) "File" else extension + " file"
    }
}
