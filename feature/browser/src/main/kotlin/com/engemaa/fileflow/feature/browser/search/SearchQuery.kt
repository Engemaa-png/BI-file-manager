package com.engemaa.fileflow.feature.browser.search

import com.engemaa.fileflow.core.model.SearchKind
import com.engemaa.fileflow.core.model.StorageFile

/**
 * What he typed, split into the words to look for and the filters around them.
 *
 * A search field that only takes a word makes him narrow the result by hand afterwards. The
 * filters are the four things he actually knows when he starts looking - what kind of thing it
 * is, what it is tagged, which folder it is in, and how old or how big it is - typed as short
 * words in the same field: type:image, tag:work, in:DCIM, ext:pdf, after:2025, size:>10mb.
 * Anything the parser does not recognise stays a word, because a colon in a file name is not a
 * filter.
 */
object SearchQuery {

    /** One typed query, ready to ask with. */
    data class Parsed(
        /** The words to look for, which is what the index and the walk are given. */
        val text: String,
        val filters: Filters,
        /** The pieces that looked like filters but are not ones this app knows. */
        val unknown: List<String> = emptyList(),
    ) {
        /** Whether there is anything to search for at all. */
        val isEmpty: Boolean get() = text.isEmpty() && filters.isEmpty
    }

    /** What the words have to be found inside. */
    data class Filters(
        val kinds: Set<SearchKind> = emptySet(),
        val extensions: Set<String> = emptySet(),
        val tags: Set<String> = emptySet(),
        val folders: List<String> = emptyList(),
        /** Only files changed on or after this moment. */
        val after: Long? = null,
        /** Only files changed before this moment. */
        val before: Long? = null,
        val minBytes: Long? = null,
        val maxBytes: Long? = null,
    ) {
        val isEmpty: Boolean
            get() = kinds.isEmpty() && extensions.isEmpty() && tags.isEmpty() &&
                folders.isEmpty() && after == null && before == null &&
                minBytes == null && maxBytes == null
    }

    private val KIND_WORDS = mapOf(
        "image" to SearchKind.IMAGES, "images" to SearchKind.IMAGES, "photo" to SearchKind.IMAGES,
        "video" to SearchKind.VIDEO, "videos" to SearchKind.VIDEO,
        "audio" to SearchKind.AUDIO, "music" to SearchKind.AUDIO, "sound" to SearchKind.AUDIO,
        "text" to SearchKind.TEXT, "doc" to SearchKind.TEXT, "document" to SearchKind.TEXT,
        "archive" to SearchKind.ARCHIVES, "archives" to SearchKind.ARCHIVES,
        "zip" to SearchKind.ARCHIVES,
        "folder" to SearchKind.FOLDERS, "folders" to SearchKind.FOLDERS,
        "file" to SearchKind.FILES, "files" to SearchKind.FILES,
    )

    fun parse(typed: String): Parsed {
        val words = mutableListOf<String>()
        val kinds = mutableSetOf<SearchKind>()
        val extensions = mutableSetOf<String>()
        val tags = mutableSetOf<String>()
        val folders = mutableListOf<String>()
        var after: Long? = null
        var before: Long? = null
        var minBytes: Long? = null
        var maxBytes: Long? = null
        val unknown = mutableListOf<String>()

        typed.trim().split(WHITESPACE).filter { it.isNotEmpty() }.forEach { piece ->
            val colon = piece.indexOf(':')
            if (colon <= 0) {
                words += piece
                return@forEach
            }
            val key = piece.substring(0, colon).lowercase()
            val value = piece.substring(colon + 1)
            if (value.isEmpty()) {
                words += piece
                return@forEach
            }
            when (key) {
                "type", "kind" -> KIND_WORDS[value.lowercase()]?.let { kinds += it }
                    ?: unknown.add(piece)
                "ext", "extension" -> extensions += value.removePrefix(".").lowercase()
                "tag" -> tags += value.lowercase()
                "in", "folder" -> folders += value.lowercase()
                "after", "since" -> year(value)?.let { after = it } ?: unknown.add(piece)
                "before" -> year(value)?.let { before = it } ?: unknown.add(piece)
                "size" -> size(value)?.let { (min, max) ->
                    minBytes = min
                    maxBytes = max
                } ?: unknown.add(piece)
                else -> words += piece
            }
        }

        return Parsed(
            text = words.joinToString(" "),
            filters = Filters(
                kinds = kinds,
                extensions = extensions,
                tags = tags,
                folders = folders,
                after = after,
                before = before,
                minBytes = minBytes,
                maxBytes = maxBytes,
            ),
            unknown = unknown,
        )
    }

    /**
     * Whether [file], found in [folderPath] and carrying [tags], passes the filters.
     *
     * The words are not looked at here: the index and the walk have already answered those,
     * and asking again would be a second, worse answer.
     */
    fun keeps(
        file: StorageFile,
        folderPath: String,
        tags: Set<String>,
        filters: Filters,
    ): Boolean {
        if (filters.kinds.isNotEmpty() && filters.kinds.none { it.matches(file) }) return false
        if (filters.extensions.isNotEmpty() &&
            file.extension.lowercase() !in filters.extensions
        ) {
            return false
        }
        if (filters.tags.isNotEmpty() &&
            tags.none { tag -> filters.tags.any { it.equals(tag, ignoreCase = true) } }
        ) {
            return false
        }
        if (filters.folders.isNotEmpty() &&
            filters.folders.none { folder ->
                folderPath.lowercase().contains(folder) ||
                    file.name.lowercase().contains(folder)
            }
        ) {
            return false
        }
        filters.after?.let { since ->
            val modified = file.modifiedAt ?: return false
            if (modified < since) return false
        }
        filters.before?.let { until ->
            val modified = file.modifiedAt ?: return false
            if (modified >= until) return false
        }
        filters.minBytes?.let { min ->
            val size = file.size ?: return false
            if (size < min) return false
        }
        filters.maxBytes?.let { max ->
            val size = file.size ?: return false
            if (size > max) return false
        }
        return true
    }

    /** Where the words were found, which is what the row says under the name. */
    enum class Why { NAME_START, NAME, PATH, KIND, TAG }

    /**
     * Why this row is in the answer.
     *
     * A result he cannot explain is a result he does not trust, so each row says which part of
     * it matched: the start of the name, somewhere in the name, the folder it is in, its kind,
     * or a tag. Null when the words are not in any of those, which only happens when a filter
     * alone answered.
     */
    fun why(
        file: StorageFile,
        folderPath: String,
        tags: Set<String>,
        text: String,
    ): Why? {
        val words = text.trim().split(WHITESPACE).filter { it.isNotEmpty() }
        if (words.isEmpty()) return null
        val name = file.name.lowercase()
        // The extension is part of the name, so a word that is only the type is asked about
        // first: "txt" matched the type, not the letters of a name.
        if (file.extension.isNotEmpty() &&
            words.all { it.lowercase() == file.extension.lowercase() }
        ) {
            return Why.KIND
        }
        if (words.all { name.startsWith(it.lowercase()) }) return Why.NAME_START
        if (words.all { name.contains(it.lowercase()) }) return Why.NAME
        if (words.all { folderPath.lowercase().contains(it.lowercase()) }) return Why.PATH
        if (words.all { word -> tags.any { it.contains(word, ignoreCase = true) } }) return Why.TAG
        return null
    }

    /** A year or a date, as the moment it starts. */
    private fun year(value: String): Long? {
        val clean = value.trim()
        val yearOnly = clean.toIntOrNull()?.takeIf { it in 1970..2200 }
        if (yearOnly != null) {
            return java.util.Calendar.getInstance().apply {
                clear()
                set(yearOnly, java.util.Calendar.JANUARY, 1, 0, 0, 0)
            }.timeInMillis
        }
        return try {
            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                .parse(clean)
                ?.time
        } catch (error: Exception) {
            null
        }
    }

    /** A size as he would type it: 10mb, >10mb, <1gb, 500kb. */
    private fun size(value: String): Pair<Long?, Long?>? {
        val clean = value.trim().lowercase()
        val less = clean.startsWith("<")
        val body = clean.removePrefix(">").removePrefix("<")
        val number = body.takeWhile { it.isDigit() || it == '.' }.toDoubleOrNull() ?: return null
        val unit = body.dropWhile { it.isDigit() || it == '.' }
        val scale = when (unit) {
            "", "b" -> 1L
            "k", "kb" -> 1024L
            "m", "mb" -> 1024L * 1024L
            "g", "gb" -> 1024L * 1024L * 1024L
            else -> return null
        }
        val bytes = (number * scale).toLong()
        // A size with no sign means "at least this big", which is what he means when he types
        // size:10mb: the small files are the ones he is trying to get past.
        return when {
            less -> null to bytes
            else -> bytes to null
        }
    }

    private val WHITESPACE = Regex("\\s+")
}
