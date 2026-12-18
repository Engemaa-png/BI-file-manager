package com.engemaa.fileflow.core.index

/**
 * The kinds of file a group can be limited to, instead of typing extensions by hand.
 *
 * He asked for more types an index can hold. Limiting a group meant knowing which
 * extensions a thing has and typing them into a field, so the kinds are named here and the
 * screen offers them as chips: picking Photos covers what a person means by photos.
 */
enum class IndexFileKind(val extensions: Set<String>) {
    PHOTOS(setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "dng", "raw")),
    VIDEOS(setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v", "ts")),
    MUSIC(setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "amr")),
    DOCUMENTS(
        setOf(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf",
            "odt", "ods", "odp", "csv", "md", "epub",
        ),
    ),
    ARCHIVES(setOf("zip", "7z", "rar", "tar", "gz", "bz2", "xz", "jar")),
    CODE(
        setOf(
            "kt", "java", "py", "js", "ts", "html", "css", "json", "xml", "sh",
            "c", "cpp", "h", "rs", "go", "swift", "sql", "yml", "yaml",
        ),
    ),
    APPS(setOf("apk", "aab", "xapk", "apks")),
}

object IndexTypes {

    /** The kind an extension belongs to, or null for one no kind names. */
    fun of(extension: String): IndexFileKind? {
        val clean = extension.trim().removePrefix(".").lowercase()
        if (clean.isEmpty()) return null
        return IndexFileKind.entries.firstOrNull { clean in it.extensions }
    }

    /** Every extension the chosen kinds cover. */
    fun extensionsOf(kinds: Collection<IndexFileKind>): Set<String> =
        kinds.flatMapTo(mutableSetOf()) { it.extensions }

    /** The kinds a set of extensions covers completely, for showing a chip as chosen. */
    fun kindsCoveredBy(extensions: Set<String>): Set<IndexFileKind> {
        val clean = extensions.mapTo(mutableSetOf()) { it.trim().removePrefix(".").lowercase() }
        return IndexFileKind.entries
            .filter { kind -> clean.containsAll(kind.extensions) }
            .toSet()
    }
}
