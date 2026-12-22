package com.engemaa.fileflow.core.index

import com.engemaa.fileflow.core.model.IndexAge
import com.engemaa.fileflow.core.model.SearchNote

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
    /**
     * Whether the index covers everything under it, or only the folder itself.
     *
     * A folder of finished work wants the whole tree; a folder of loose files wants the one
     * level, and walking the rest of it was wasted work he could not see a reason for.
     */
    val deep: Boolean = true,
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


    /**
     * The folders as one line, for the column that stores them.
     *
     * A path cannot hold a newline and a tab is not used in one either, so those
     * two characters separate the folders from each other and an id from its path.
     */
    fun encodeFolders(): String = folders.joinToString(FOLDER_SEPARATOR) { folder ->
        folder.id + FIELD_SEPARATOR + folder.path + FIELD_SEPARATOR + folder.name +
            FIELD_SEPARATOR + if (folder.deep) "deep" else "one"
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
                    // A folder written before this field existed covered everything, which
                    // is what it did then, so it keeps doing that.
                    deep = parts.getOrNull(3) != "one",
                )
            }
        }
    }
}

/**
 * Whether a group waits to be told, or keeps itself up to date.
 *
 * The words for these two are resource ids in the app: an enum carrying English puts that
 * English on an Arabic screen.
 */
enum class IndexUpdateMode {
    MANUAL,
    AUTOMATIC,
}

/**
 * How often an automatic group rebuilds.
 *
 * There is no "never" here: that is [IndexUpdateMode.MANUAL], which is a
 * different question from how often, and mixing the two made the setting read as
 * one list where one entry was not a frequency at all.
 */
enum class IndexFrequency(val millis: Long) {
    /** Rebuilt the next time the app opens, however long that takes. */
    ON_OPEN(0L),

    /** Rebuilt every time the folder it covers is opened. Only a group of folders can say this. */
    ON_FOLDER_OPEN(0L),
    HOURLY(60L * 60L * 1000L),
    DAILY(24L * 60L * 60L * 1000L),
    WEEKLY(7L * 24L * 60L * 60L * 1000L),
}

/** What a group knows about its last build. */
data class IndexState(
    val builtAt: Long = 0L,
    val entries: Int = 0,
) {
    val exists: Boolean get() = builtAt > 0L

    /**
     * How old this build is, in English.
     *
     * Only the search result lines use it, and that screen has not been moved to translated
     * text yet: it is on the list. The index groups page builds its own line, in the language
     * the app is speaking, in IndexWords.kt.
     */
    /** How old this build is, for the screen to put into words. */
    fun age(): IndexAge = IndexAge(exists = exists, entries = entries, builtAt = builtAt)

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
    /**
     * How many hours, days or weeks between builds.
     *
     * He asked to pick the number himself: "every 3 hours" is a thing a person wants and the
     * fixed hourly/daily/weekly list could not say. One is what a group gets unless he says
     * otherwise, so the old choices still mean what they meant.
     */
    val every: Int = 1,
    val state: IndexState = IndexState(),
) {
    /** Whether it is time to build this group again. */
    fun due(now: Long): Boolean = when (updateMode) {
        IndexUpdateMode.MANUAL -> false
        // "Every time the app opens" is decided by the app opening, not a clock.
        IndexUpdateMode.AUTOMATIC -> when (frequency) {
            // Both of these are decided by something opening, not by a clock.
            IndexFrequency.ON_OPEN, IndexFrequency.ON_FOLDER_OPEN -> false
            else -> !state.exists || now - state.builtAt >= frequency.millis * every.coerceAtLeast(1)
        }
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

    /**
     * The groups that should be built because [folderId] was just opened.
     *
     * Only the ones he set to "every time the folder opens", and only when the folder they
     * cover is the one being opened: opening another folder is not the moment they asked for.
     */
    fun dueOnFolderOpen(groups: List<IndexGroup>, folderId: String, now: Long): List<IndexGroup> =
        groups.filter { group ->
            group.updateMode == IndexUpdateMode.AUTOMATIC &&
                group.frequency == IndexFrequency.ON_FOLDER_OPEN &&
                group.scope.folders.any { it.id == folderId }
        }
}

/** Rules for the list of groups itself, kept here so every screen agrees. */
object IndexGroupRules {

    /**
     * The first number a new group can be given.
     *
     * The name itself is made where it is shown, in the language the app is speaking, so
     * the caller says how a number becomes a name and the rule counts until that name is
     * free.
     */
    fun nextNumber(existing: List<IndexGroup>, nameOf: (Int) -> String): Int {
        val taken = existing.map { it.name.lowercase() }.toSet()
        var number = 1
        while (nameOf(number).lowercase() in taken) number++
        return number
    }

    /** Why a name cannot be used, as a reason rather than as a sentence. */
    enum class NameProblem {
        /** Nothing was typed. */
        BLANK,

        /** Longer than a row can show. */
        TOO_LONG,

        /** Another group already answers to it. */
        TAKEN,
    }

    /**
     * Whether a name can be used, and why not when it cannot.
     *
     * Null means yes. A blank name leaves a row nobody can recognise, and a
     * duplicate makes two groups look like one.
     */
    fun nameProblem(
        name: String,
        existing: List<IndexGroup>,
        ignoreId: String? = null,
    ): NameProblem? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return NameProblem.BLANK
        if (trimmed.length > 40) return NameProblem.TOO_LONG
        val clash = existing.any { it.id != ignoreId && it.name.equals(trimmed, ignoreCase = true) }
        if (clash) return NameProblem.TAKEN
        return null
    }
}

/** Which way a search was answered, which the results say out loud. */
enum class SearchMode {
    /** The indexes first, and the live scan only when they have nothing. */
    SMART,

    /** One named group, and nothing else. */
    IN_GROUP,

    /**
     * The whole device, walked now, with no index involved.
     *
     * He asked for it as a third choice beside the two: a smart scan answers from what was
     * built and only walks when nothing is built, and "scan in" answers from one group. This
     * one does not care what is built - it reads every folder the app can reach and says how
     * much of it it looked at, because "search everything" is sometimes exactly the question.
     */
    FULL,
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

    /** Where the results came from, for the line under the count. */
    fun note(asked: List<IndexGroup>): SearchNote? = when (asked.size) {
        0 -> null
        1 -> SearchNote.FromOneGroup(asked[0].name, asked[0].state.age())
        else -> SearchNote.FromNewest(
            groups = asked.size,
            age = asked.maxByOrNull { it.state.builtAt }!!.state.age(),
        )
    }
}

/**
 * Revalidation: a result from a group is only a claim until the device agrees.
 *
 * Every hit is checked before it is opened, and one that is gone is reported as
 * gone rather than opened into an error.
 */
object IndexRevalidation {

    fun verdict(stillThere: Boolean): RevalidationVerdict =
        if (stillThere) RevalidationVerdict.PRESENT else RevalidationVerdict.GONE
}

/** What a revalidation found: the file is still there, or it has gone. */
enum class RevalidationVerdict {
    PRESENT,
    GONE,
}
