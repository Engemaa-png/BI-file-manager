package com.engemaa.fileflow.core.archive

/**
 * The two rules the creation screen needs about what goes into an archive.
 *
 * Both are his: leave out names he does not want in (exceptions like `*.tmp`), and do not
 * spend time and battery deflating what is already compressed (pictures and video).
 */
object ArchiveRules {

    /** Endings of things that are already compressed, so packing them again buys nothing. */
    private val ALREADY_PACKED = setOf(
        // pictures
        "jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "avif", "bmp", "tif", "tiff",
        // video
        "mp4", "m4v", "mkv", "mov", "avi", "webm", "3gp", "flv", "wmv", "mpg", "mpeg",
        // sound
        "mp3", "m4a", "aac", "ogg", "oga", "opus", "flac", "wma",
        // archives and packages
        "zip", "7z", "rar", "gz", "bz2", "xz", "zst", "apk", "aab", "jar", "docx", "xlsx",
        "pptx", "epub",
    )

    /** True when [name] is something that is already compressed. */
    fun isAlreadyCompressed(name: String): Boolean {
        val extension = name.substringAfterLast('.', "").lowercase()
        return extension.isNotEmpty() && extension in ALREADY_PACKED
    }

    /**
     * True when [name] matches any of [patterns].
     *
     * A pattern is what a person types: `*.tmp`, `thumbs.db`, `photo?.jpg`. Only `*` and `?`
     * mean anything, matching anything and one character, and the comparison ignores case
     * because a name on a phone usually does. A pattern with no wildcard matches the whole
     * name, so typing `*.tmp` and typing `notes.txt` both do what they look like.
     */
    fun matches(patterns: List<String>, name: String): Boolean {
        if (patterns.isEmpty()) return false
        val plain = name.substringAfterLast('/')
        return patterns.any { pattern -> matchesOne(pattern.trim(), plain) }
    }

    /** True when [name] should be left out of a new archive. */
    fun isExcluded(patterns: List<String>, name: String): Boolean = matches(patterns, name)

    private fun matchesOne(pattern: String, name: String): Boolean {
        if (pattern.isEmpty()) return false
        val regex = StringBuilder("^")
        pattern.forEach { character ->
            when (character) {
                '*' -> regex.append(".*")
                '?' -> regex.append('.')
                else -> regex.append(Regex.escape(character.toString()))
            }
        }
        regex.append('$')
        return Regex(regex.toString(), RegexOption.IGNORE_CASE).matches(name)
    }
}
