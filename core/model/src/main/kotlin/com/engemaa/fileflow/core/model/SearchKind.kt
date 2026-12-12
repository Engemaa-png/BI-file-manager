package com.engemaa.fileflow.core.model

/**
 * What a search is narrowed to.
 *
 * These are kinds of file, not folders to look in: the scan already covers the
 * folder being browsed and everything under it, so a filter only decides which
 * of the results are worth showing.
 */
enum class SearchKind {
    ALL,
    FOLDERS,
    FILES,
    IMAGES,
    TEXT,
    AUDIO,
    VIDEO,
    ARCHIVES,
    ;

    /** True when [file] belongs to this kind. */
    fun matches(file: StorageFile): Boolean {
        val extension = FileNames.extensionOf(file.name, file.isDirectory).lowercase()
        return when (this) {
            ALL -> true
            FOLDERS -> file.isDirectory
            FILES -> !file.isDirectory
            IMAGES -> !file.isDirectory && extension in IMAGE_EXTENSIONS
            TEXT -> !file.isDirectory && extension in TEXT_EXTENSIONS
            AUDIO -> !file.isDirectory && extension in AUDIO_EXTENSIONS
            VIDEO -> !file.isDirectory && extension in VIDEO_EXTENSIONS
            ARCHIVES -> !file.isDirectory && extension in ARCHIVE_EXTENSIONS
        }
    }

    /** The word on the filter chip. */
    val label: String
        get() = when (this) {
            ALL -> "All"
            FOLDERS -> "Folders"
            FILES -> "Files"
            IMAGES -> "Pictures"
            TEXT -> "Text"
            AUDIO -> "Audio"
            VIDEO -> "Video"
            ARCHIVES -> "Archives"
        }

    companion object {
        private val IMAGE_EXTENSIONS =
            setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "heic", "heif")
        private val TEXT_EXTENSIONS = setOf(
            "txt", "md", "markdown", "log", "csv", "json", "xml", "html", "htm",
            "css", "js", "kt", "kts", "java", "py", "sh", "yml", "yaml", "ini", "cfg",
        )
        private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "m4a", "ogg", "flac", "aac")
        private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "mov", "webm", "avi", "3gp")
        private val ARCHIVE_EXTENSIONS = setOf("zip")
    }
}
