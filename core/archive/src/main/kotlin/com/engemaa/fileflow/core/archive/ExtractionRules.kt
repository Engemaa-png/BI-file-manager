package com.engemaa.fileflow.core.archive

/**
 * What to do about names that are already in the folder being extracted into.
 *
 * He asked for the four answers on the extraction screen - ask, replace all, skip all, rename
 * all - and for the rename to use the pattern the app already has. The answer is worked out
 * here, before anything is written, so the screen can say what will happen to every entry
 * instead of asking once per file.
 */
enum class ExistingNameChoice {
    /** Ask about each clash as it comes up. */
    ASK,

    /** Write over what is there. */
    REPLACE_ALL,

    /** Leave what is there and drop the entry that clashes. */
    SKIP_ALL,

    /** Keep both: the entry that comes out gets "name (1).ext". */
    RENAME_ALL,
}

/**
 * What an extraction will do, entry by entry.
 *
 * [writes] maps an entry's path inside the archive to the name it will be written under, so a
 * renamed entry is visible before anything happens. [skipped] is what will not be written at
 * all. Entries that clash and are set to ASK are left out of both: the screen asks about them
 * and plans again with the answer.
 */
data class ExtractionPlan(
    val writes: Map<String, String> = emptyMap(),
    val skipped: List<String> = emptyList(),
    val asking: List<String> = emptyList(),
    /** How many entries will be written over a name that is already there. */
    val replaced: Int = 0,
) {
    /** How many entries will land under a name other than their own. */
    val renamed: Int get() = writes.count { (from, to) -> from != to }
}

object ExtractionRules {

    /**
     * Plans [entries] against the [taken] names already in the destination folder.
     *
     * The names inside the archive are treated as paths, so a clash is judged on the last
     * step of each: two entries in different folders can both be called notes.txt without
     * clashing, because they land in different folders.
     */
    fun plan(
        entries: List<ZipEntryInfo>,
        taken: Set<String>,
        choice: ExistingNameChoice,
        /** The name the rename pattern produced for an entry, when he chose one. */
        renameWith: (String) -> String? = { null },
    ): ExtractionPlan = plan(
        entries = entries,
        taken = taken,
        answers = emptyMap(),
        fallback = choice,
        renameWith = renameWith,
    )

    /**
     * Plans with one answer per clashing name, and [fallback] for anything not named.
     *
     * This is what "ask me" needs: he answers once, before anything is written, and every
     * name he answered for gets its own answer while the rest follow the one he applied to
     * all of them. An entry whose answer is still ASK stays in [ExtractionPlan.asking] and
     * is not written, so the question can be asked again rather than guessed.
     */
    fun plan(
        entries: List<ZipEntryInfo>,
        taken: Set<String>,
        answers: Map<String, ExistingNameChoice>,
        fallback: ExistingNameChoice,
        /** The name the rename pattern produced for an entry, when he chose one. */
        renameWith: (String) -> String? = { null },
    ): ExtractionPlan {
        val writes = LinkedHashMap<String, String>()
        val skipped = mutableListOf<String>()
        val asking = mutableListOf<String>()
        val used = taken.toMutableSet()
        var replaced = 0

        for (entry in entries) {
            if (entry.isDirectory) {
                writes[entry.path] = entry.path
                continue
            }
            val name = ArchiveEntryNames.nameOf(entry.path)
            val clashes = name in used
            val choice = answers[name] ?: fallback
            when {
                !clashes -> {
                    writes[entry.path] = entry.path
                    used += name
                }
                choice == ExistingNameChoice.REPLACE_ALL -> {
                    writes[entry.path] = entry.path
                    used += name
                    replaced++
                }
                choice == ExistingNameChoice.SKIP_ALL -> skipped += entry.path
                choice == ExistingNameChoice.ASK -> asking += entry.path
                else -> {
                    val wanted = renameWith(entry.path)?.trim()
                    val renamed = if (!wanted.isNullOrEmpty() && wanted != name) {
                        ArchiveConflictRules.unique(wanted, used)
                    } else {
                        ArchiveConflictRules.unique(entry.path, used)
                    }
                    writes[entry.path] = renamed
                    used += ArchiveEntryNames.nameOf(renamed)
                }
            }
        }
        return ExtractionPlan(
            writes = writes,
            skipped = skipped,
            asking = asking,
            replaced = replaced,
        )
    }

    /**
     * How many bytes an extraction will need, from what the archive says its entries hold.
     *
     * The check before starting is his: better to say there is no room now than to stop
     * halfway with a folder full of pieces. Entries that do not say their size are counted as
     * nothing here, because guessing them would make the check wrong in the direction that
     * matters less.
     */
    fun requiredBytes(entries: List<ZipEntryInfo>): Long =
        entries.filterNot { it.isDirectory }.sumOf { if (it.size > 0) it.size else 0L }
}

/** The last step of a path, which is the name a person sees. */
internal object ArchiveEntryNames {
    fun nameOf(path: String): String = path.trimEnd('/').substringAfterLast('/')
}
