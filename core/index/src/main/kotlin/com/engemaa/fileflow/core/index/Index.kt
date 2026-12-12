package com.engemaa.fileflow.core.index

/**
 * The search index: what it holds, what it covers, and how a search asks it.
 *
 * The live scan stays exactly as it is. The index is the other way to search, for
 * when walking the storage again is the wrong answer: it is built once, kept on
 * the device, and queried. He was explicit about the honesty it needs, and it
 * shows up here in three places: an index records when it was built, it says what
 * it covers, and a result from it is checked again before it is opened, because a
 * file can move or go after the index was written.
 */

/** One file or folder as the index remembers it. */
data class IndexEntry(
    val fileId: String,
    val providerId: String,
    val name: String,
    val folderId: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val modifiedAt: Long?,
) {
    val extension: String
        get() = if (isDirectory) "" else name.substringAfterLast('.', "").lowercase()
}

/** What an index covers, which is what he chooses in Settings. */
enum class IndexScopeKind {
    /** Everything the app can reach. */
    EVERYTHING,

    /** One folder and everything inside it. */
    FOLDER,

    /** Only files of the extensions he picked, wherever they are. */
    EXTENSIONS,
}

data class IndexScope(
    val kind: IndexScopeKind = IndexScopeKind.EVERYTHING,
    /** The folder for [IndexScopeKind.FOLDER]. */
    val folderId: String? = null,
    /** The folder's own path, so anything under it can be recognised. */
    val folderPath: String = "",
    /** The extensions for [IndexScopeKind.EXTENSIONS], without dots. */
    val extensions: Set<String> = emptySet(),
) {
    /** Whether this scope covers [entry] at all. */
    fun covers(entry: IndexEntry): Boolean = when (kind) {
        IndexScopeKind.EVERYTHING -> true
        IndexScopeKind.FOLDER -> entry.folderId == folderId ||
            (folderPath.isNotEmpty() && entry.path.startsWith(folderPath + "/"))

        IndexScopeKind.EXTENSIONS -> !entry.isDirectory && entry.extension in extensions
    }

    fun describe(): String = when (kind) {
        IndexScopeKind.EVERYTHING -> "Everything the app can reach"
        IndexScopeKind.FOLDER -> "One folder and everything inside it"
        IndexScopeKind.EXTENSIONS ->
            if (extensions.isEmpty()) {
                "No extensions chosen yet"
            } else {
                "Only " + extensions.sorted().joinToString(", ") { "." + it }
            }
    }
}

/** How often an automatic reindex should happen. */
enum class IndexFrequency(val label: String, val millis: Long) {
    /** Only when he presses Reindex. */
    MANUAL("Only when I ask", 0L),
    ON_OPEN("Every time the app opens", 0L),
    HOURLY("Every hour", 60L * 60L * 1000L),
    DAILY("Every day", 24L * 60L * 60L * 1000L),
    WEEKLY("Every week", 7L * 24L * 60L * 60L * 1000L),
}

/** What a stored index knows about itself. */
data class IndexState(
    val builtAt: Long = 0L,
    val entries: Int = 0,
    val scope: IndexScope = IndexScope(),
    val frequency: IndexFrequency = IndexFrequency.MANUAL,
) {
    val exists: Boolean get() = builtAt > 0L

    /** Whether it is time to build it again. */
    fun due(now: Long): Boolean = when (frequency) {
        IndexFrequency.MANUAL -> false
        // "Every time the app opens" is decided by the app opening, not by a clock.
        IndexFrequency.ON_OPEN -> false
        else -> !exists || now - builtAt >= frequency.millis
    }

    /** The line under the search results, saying where they came from. */
    fun describe(now: Long): String {
        if (!exists) return "No index yet"
        val age = now - builtAt
        val whenText = when {
            age < MINUTE -> "a moment ago"
            age < HOUR -> (age / MINUTE).toString() + " minutes ago"
            age < DAY -> (age / HOUR).toString() + if (age / HOUR == 1L) " hour ago" else " hours ago"
            else -> (age / DAY).toString() + if (age / DAY == 1L) " day ago" else " days ago"
        }
        return entries.toString() + " items, built " + whenText
    }

    private companion object {
        const val MINUTE = 60L * 1000L
        const val HOUR = 60L * MINUTE
        const val DAY = 24L * HOUR
    }
}

/** Which way a search was answered, which the results say out loud. */
enum class SearchMode(val label: String) {
    LIVE("Live scan"),
    INDEX("Index"),
}

/** What the index is asked for. */
data class IndexQuery(
    val text: String,
    val extensions: Set<String> = emptySet(),
    val includeDirectories: Boolean = true,
) {
    val needle: String get() = text.trim().lowercase()

    /** Whether one entry matches. A name match is a case-insensitive substring. */
    fun matches(entry: IndexEntry): Boolean {
        if (entry.isDirectory && !includeDirectories) return false
        if (extensions.isNotEmpty() && entry.extension !in extensions) return false
        if (needle.isEmpty()) return extensions.isNotEmpty()
        return entry.name.lowercase().contains(needle)
    }
}

/**
 * Revalidation: a result from an index is only a claim until the device agrees.
 *
 * Every hit is checked before it is opened, and one that is gone is reported as
 * gone rather than opened into an error.
 */
object IndexRevalidation {

    fun verdict(stillThere: Boolean): String = if (stillThere) {
        "Still there"
    } else {
        "Gone: it has moved or been deleted since the index was built"
    }
}
