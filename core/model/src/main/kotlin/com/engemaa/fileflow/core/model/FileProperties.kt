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
    ): FileProperties = FileProperties(
        name = file.name,
        kind = kindOf(file),
        sizeLabel = if (file.isDirectory) "Folder" else formatSize(file.size).ifEmpty { "Unknown" },
        modifiedLabel = file.modifiedAt?.let(modifiedFormatter),
        location = location,
        mimeLabel = file.mimeType?.takeIf { it.isNotBlank() && it != "application/octet-stream" },
        readable = capabilities.canRead,
        writable = capabilities.canWrite,
    )

    fun kindOf(file: StorageFile): String {
        if (file.isDirectory) return "Folder"
        val extension = file.extension.uppercase()
        return if (extension.isEmpty()) "File" else extension + " file"
    }
}
