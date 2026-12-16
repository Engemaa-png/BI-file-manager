package com.engemaa.fileflow.core.model

/**
 * What a folder holds, counted.
 *
 * The counts, not a sentence: the screen that shows them words them in the language the app
 * is speaking, and this module has no strings of its own.
 */
data class FolderContents(
    val bytes: Long,
    val files: Int,
    val folders: Int,
    /** Whether the walk stopped before it had counted everything it holds. */
    val truncated: Boolean = false,
)

/**
 * One item, described in facts.
 *
 * Everything here is something a screen can say in any language: a size already written the
 * way the app writes sizes, a day as a moment in time, a flag for a folder. The words - "PDF
 * file", "Folder", "1 file in 2 folders" - belong to the screen, because only it knows which
 * language is on.
 */
data class FileProperties(
    val name: String,
    val isDirectory: Boolean,
    /** The file's own ending, empty for a file without one. */
    val extension: String,
    /** The size as the app writes one, empty for a folder or a size nobody knows. */
    val sizeLabel: String,
    val modifiedAt: Long?,
    val location: String,
    val mimeType: String?,
    val readable: Boolean,
    val writable: Boolean,
    /** What a folder holds, once the walk that counts it has finished. */
    val contents: FolderContents? = null,
)

object FilePropertyBuilder {

    /**
     * @param location the folder path as the user sees it, such as "Internal storage / Download"
     */
    fun describe(
        file: StorageFile,
        location: String,
        capabilities: ProviderCapabilities,
    ): FileProperties = FileProperties(
        name = file.name,
        isDirectory = file.isDirectory,
        extension = file.extension,
        sizeLabel = file.displaySize,
        modifiedAt = file.modifiedAt,
        location = location,
        mimeType = file.mimeType?.takeIf { it.isNotBlank() && it != "application/octet-stream" },
        readable = capabilities.canRead,
        writable = capabilities.canWrite,
    )

    fun contents(bytes: Long, files: Int, folders: Int, truncated: Boolean): FolderContents =
        FolderContents(bytes = bytes, files = files, folders = folders, truncated = truncated)
}
