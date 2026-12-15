package com.engemaa.fileflow.core.index

/**
 * The search index: what it holds, what it covers, and how a search asks it.
 *
 * An index is not one thing but a list of named groups. He asked for that shape
 * himself: one group for his .py files, rebuilt only when he says so, another for
 * two folders, and each group with its own idea of when it rebuilds. So a group
 * owns its scope, its update mode and its last build, and a search asks the
 * groups rather than "the index".
 *
 * The live scan stays exactly as it is. Three things keep it honest: a build
 * records when it happened, a group says what it covers, and a result from a
 * group is checked again before it is opened, because a file can move or go after
 * the group was built.
 */

/** One file or folder as a group remembers it. */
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

/** What a group covers, which is what he picks when he creates it. */
enum class IndexScopeKind {
    /** Everything the app can reach. */
    EVERYTHING,

    /** One folder and everything inside it. */
    FOLDER,

    /** Only files of the extensions he picked, wherever they are. */
    EXTENSIONS,
}

/** One folder a group covers, with the path a build writes its children under. */
data class IndexFolder(
    val id: String,
    val path: String,
    /** What the folder is called, for the row that lists it. */
    val name: String = path.substringAfterLast('/'),
)

/**
 * What a group covers.
 *
 * A folder group covers as many folders as he adds, because the case he described
 * was exactly that: one group over folder 1 and folder 2. Each folder keeps its
 * own id, for walking from it, and its own path, for recognising what is under it
 * when the walk started somewhere else.
 */
data class IndexScope(
    val kind: IndexScopeKind = IndexScopeKind.EVERYTHING,
    /** The folders for [IndexScopeKind.FOLDER], in the order he added them. */
    val folders: List<IndexFolder> = emptyList(),
    /** The extensions for [IndexScopeKind.EXTENSIONS], without dots. */
    val extensions: Set<String> = emptySet(),
) {
    /** Whether this scope covers [entry] at all. */
    fun covers(entry: IndexEntry): Boolean = when (kind) {
        IndexScopeKind.EVERYTHING -> true
        IndexScopeKind.FOLDER -> folders.any { folder ->
            entry.folderId == folder.id ||
                (folder.path.isNotEmpty() && entry.path.startsWith(folder.path + "/"))
        }

        IndexScopeKind.EXTENSIONS -> !entry.isDirectory && entry.extension in extensions
    }

    fun describe(): String = when (kind) {
        IndexScopeKind.EVERYTHING -> "Everything the app can reach"
        IndexScopeKind.FOLDER -> when (folders.size) {
            0 -> "No folder chosen yet"
            1 -> folders[0].name
            else -> folders.size.toString() + " folders"
        }

        IndexScopeKind.EXTENSIONS ->
            if (extensions.isEmpty()) {
                "No extensions chosen yet"
            } else {
                "Only " + extensions.sorted().joinToString(", ") { "." + it }
            }
    }

    /**
     * The folders as one line, for the column that stores them.
     *
     * A path cannot hold a newline and a tab is not used in one either, so those
     * two characters separate the folders from each other and an id from its path.
     */
    fun encodeFolders(): String = folders.joinToString(FOLDER_SEPARATOR) { folder ->
        folder.id + FIELD_SEPARATOR + folder.path + FIELD_SEPARATOR + folder.name
    }

    companion object {
        private const val FOLDER_SEPARATOR = "\n"
        private const val FIELD_SEPARATOR = "\t"

        /** Reads back what [encodeFolders] wrote, dropping anything unreadable. */
        fun decodeFolders(encoded: String?): List<IndexFolder> {
            if (encoded.isNullOrEmpty()) return emptyList()
            return encoded.split(FOLDER_SEPARATOR).mapNotNull { row ->
                val parts = row.split(FIELD_SEPARATOR)
                if (parts.size < 2 || parts[0].isEmpty()) return@mapNotNull null
                IndexFolder(
                    id = parts[0],
                    path = parts[1],
                    name = parts.getOrNull(2)?.takeIf { it.isNotEmpty() } ?: parts[1].substringAfterLast('/'),
                )
            }
        }
    }
}

/** Whether a group waits to be told, or keeps itself up to date. */
enum class IndexUpdateMode(val label: String) {
    MANUAL("Only when I rebuild it"),
    AUTOMATIC("Rebuild it for me"),
}

/**
 * How often an automatic group rebuilds.
 *
 * There is no "never" here: that is [IndexUpdateMode.MANUAL], which is a
 * different question from how often, and mixing the two made the setting read as
 * one list where one entry was not a frequency at all.
 */
enum class IndexFrequency(val label: String, val millis: Long) {
    /** Rebuilt the next time the app opens, however long that takes. */
    ON_OPEN("Every time the app opens", 0L),
    HOURLY("Every hour", 60L * 60L * 1000L),
    DAILY("Every day", 24L * 60L * 60L * 1000L),
    WEEKLY("Every week", 7L * 24L * 60L * 60L * 1000L),
}

/** What a group knows about its last build. */
data class IndexState(
    val builtAt: Long = 0L,
    val entries: Int = 0,
) {
    val exists: Boolean get() = builtAt > 0L

    /** The line saying how old this group's build is. */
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

/**
 * One named index the user created.
 *
 * The name is his, so the app never invents a meaning for it: a group called
 * "Python" is whatever he pointed at. Everything else is what a build needs.
 */
data class IndexGroup(
    val id: String,
    val name: String,
    val scope: IndexScope = IndexScope(),
    val updateMode: IndexUpdateMode = IndexUpdateMode.MANUAL,
    val frequency: IndexFrequency = IndexFrequency.DAILY,
    val state: IndexState = IndexState(),
) {
    /** Whether it is time to build this group again. */
    fun due(now: Long): Boolean = when (updateMode) {
        IndexUpdateMode.MANUAL -> false
        // "Every time the app opens" is decided by the app opening, not a clock.
        IndexUpdateMode.AUTOMATIC -> when (frequency) {
            IndexFrequency.ON_OPEN -> false
            else -> !state.exists || now - state.builtAt >= frequency.millis
        }
    }

    /** One line for the row in the side sheet and in Settings. */
    fun describe(): String {
        val update = when (updateMode) {
            IndexUpdateMode.MANUAL -> "rebuilt only when I ask"
            IndexUpdateMode.AUTOMATIC -> "rebuilt " + frequency.label.lowercase()
        }
        return scope.describe() + ", " + update
    }
}

/**
 * When the app opening should rebuild something.
 *
 * A manual group is never rebuilt behind his back. An automatic one is rebuilt
 * when its period has passed, and one set to "every time the app opens" is due at
 * every opening, which is what its label says. This is the one place that decides,
 * so the answer cannot drift between screens.
 */
object IndexRebuildRules {

    /**
     * The groups a clock should rebuild: automatic ones whose own interval has passed.
     *
     * "When the app opens" is deliberately not here. It means what it says, and a clock
     * that rebuilt those too would make the choice meaningless.
     */
    fun dueOnClock(groups: List<IndexGroup>, now: Long): List<IndexGroup> = groups.filter { group ->
        group.updateMode == IndexUpdateMode.AUTOMATIC &&
            group.frequency != IndexFrequency.ON_OPEN &&
            group.due(now)
    }

    fun dueOnOpen(groups: List<IndexGroup>, now: Long): List<IndexGroup> = groups.filter { group ->
        when (group.updateMode) {
            IndexUpdateMode.MANUAL -> false
            IndexUpdateMode.AUTOMATIC -> if (group.frequency == IndexFrequency.ON_OPEN) {
                true
            } else {
                group.due(now)
            }
        }
    }
}

/** Rules for the list of groups itself, kept here so every screen agrees. */
object IndexGroupRules {

    /** The name a new group gets, counting up until it is not taken. */
    fun nextName(existing: List<IndexGroup>): String {
        val taken = existing.map { it.name.lowercase() }.toSet()
        var number = 1
        while (("index " + number) in taken) number++
        return "Index " + number
    }

    /**
     * Whether a name can be used, and why not when it cannot.
     *
     * Null means yes. A blank name leaves a row nobody can recognise, and a
     * duplicate makes two groups look like one.
     */
    fun nameProblem(name: String, existing: List<IndexGroup>, ignoreId: String? = null): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "Give the index a name"
        if (trimmed.length > 40) return "That name is too long"
        val clash = existing.any { it.id != ignoreId && it.name.equals(trimmed, ignoreCase = true) }
        if (clash) return "There is already an index called " + trimmed
        return null
    }
}

/** Which way a search was answered, which the results say out loud. */
enum class SearchMode(val label: String) {
    /** The indexes first, and the live scan only when they have nothing. */
    SMART("Smart scan"),

    /** One named group, and nothing else. */
    IN_GROUP("Scan in"),
}

/** What a group is asked for. */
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
 * What a search across groups does, and how it says so.
 *
 * The default is a smart scan: the groups are asked first, newest build first
 * because it is the least stale, and the live scan runs only when every group
 * comes back empty. A search inside one group is the other choice, and it never
 * falls back, because "search in this index" means exactly that.
 */
object IndexSearchRules {

    /** The groups a smart scan can ask at all, newest build first. */
    fun order(groups: List<IndexGroup>): List<IndexGroup> =
        groups.filter { it.state.exists }.sortedByDescending { it.state.builtAt }

    /** "1 match" or "7 matches", so the count never reads like a machine wrote it. */
    fun matches(count: Int): String = if (count == 1) "1 match" else count.toString() + " matches"

    /** The count line for a smart scan that found [hits] across [asked] groups. */
    fun acrossGroups(hits: Int, asked: Int): String = when {
        hits == 0 -> "No matches in the " + (if (asked == 1) "index" else asked.toString() + " indexes")
        else -> matches(hits) + " in the " + (if (asked == 1) "index" else asked.toString() + " indexes")
    }

    /** The count line for a search inside one group. */
    fun inGroup(hits: Int, group: IndexGroup): String = when (hits) {
        0 -> "No matches in " + group.name
        else -> matches(hits) + " in " + group.name
    }

    /** The line saying which groups answered, and how old the newest of them is. */
    fun acrossGroupsNote(asked: List<IndexGroup>, now: Long): String = when (asked.size) {
        0 -> ""
        1 -> "From " + asked[0].name + ": " + asked[0].state.describe(now)
        else -> "From " + asked.size.toString() + " indexes, the newest " +
            asked.maxByOrNull { it.state.builtAt }!!.state.describe(now)
    }

    /** The line saying which group answered. */
    fun inGroupNote(group: IndexGroup, now: Long): String =
        "From " + group.name + ": " + group.state.describe(now)

    /** What a smart scan says when the indexes had nothing and the scan ran instead. */
    const val FELL_BACK: String =
        "Nothing in the indexes, so this is a live scan of the folders"
}

/**
 * Revalidation: a result from a group is only a claim until the device agrees.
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
