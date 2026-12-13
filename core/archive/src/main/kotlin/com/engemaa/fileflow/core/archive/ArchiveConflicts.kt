package com.engemaa.fileflow.core.archive

/**
 * What to do when two things would end up with the same name inside an archive.
 *
 * It happens as soon as he compresses "as they are": two folders each holding a
 * `notes.txt` give the archive two entries with one name. Zip allows it and the
 * extraction then has to untangle it, which is a mess he never asked for, so the
 * question is asked at the point where he can still answer it.
 */
enum class ArchiveConflictChoice {
    /** He types the name the second one should have. */
    RENAME,

    /** The later one goes in place of the earlier one. */
    OVERWRITE,

    /** The later one becomes "notes (1).txt". */
    SUFFIX,
}

/**
 * What should happen by itself, set in Settings.
 *
 * "Ask me" is the default and the honest starting point: he has not said, so the
 * app does not decide for him. Renaming cannot be a default, because the new name
 * has to come from him, so choosing it as the default still asks the question.
 */
enum class ArchiveConflictDefault(val label: String) {
    ASK("Ask me"),
    RENAME("Rename one of them"),
    OVERWRITE("Overwrite"),
    SUFFIX("Add a number"),
    ;

    /** The answer this default applies without asking, or null when it has to ask. */
    val automatic: ArchiveConflictChoice?
        get() = when (this) {
            ASK, RENAME -> null
            OVERWRITE -> ArchiveConflictChoice.OVERWRITE
            SUFFIX -> ArchiveConflictChoice.SUFFIX
        }
}

/**
 * The answer applied to one duplicated name.
 *
 * [renames] carries the new path for a position, [dropped] the positions left out
 * entirely, so the caller can apply it to whatever it is holding by position.
 */
data class ArchiveConflictPlan(
    val renames: Map<Int, String> = emptyMap(),
    val dropped: Set<Int> = emptySet(),
) {
    val isEmpty: Boolean get() = renames.isEmpty() && dropped.isEmpty()
}

object ArchiveConflictRules {

    /** The names that appear more than once, in the order they were first seen. */
    fun duplicates(paths: List<String>): List<String> {
        val seen = mutableSetOf<String>()
        val repeated = LinkedHashSet<String>()
        paths.forEach { path -> if (!seen.add(path)) repeated += path }
        return repeated.toList()
    }

    /**
     * Applies one answer to [duplicate].
     *
     * The first entry with that name keeps it: the later ones are the ones that
     * have to move, which is the order the files appear in the list he selected.
     */
    fun plan(
        paths: List<String>,
        duplicate: String,
        choice: ArchiveConflictChoice,
        newName: String? = null,
    ): ArchiveConflictPlan {
        val positions = paths.withIndex().filter { it.value == duplicate }.map { it.index }
        if (positions.size < 2) return ArchiveConflictPlan()
        val later = positions.drop(1)
        return when (choice) {
            ArchiveConflictChoice.OVERWRITE -> ArchiveConflictPlan(dropped = positions.dropLast(1).toSet())

            ArchiveConflictChoice.RENAME -> {
                val wanted = newName?.trim().orEmpty()
                if (wanted.isEmpty() || wanted == duplicate) return ArchiveConflictPlan()
                val taken = paths.filterNot { it == duplicate }.toMutableSet()
                val renames = mutableMapOf<Int, String>()
                later.forEach { position ->
                    val name = unique(wanted, taken)
                    taken += name
                    renames[position] = name
                }
                ArchiveConflictPlan(renames = renames)
            }

            ArchiveConflictChoice.SUFFIX -> {
                val taken = paths.toMutableSet()
                val renames = mutableMapOf<Int, String>()
                later.forEach { position ->
                    val name = unique(duplicate, taken)
                    taken += name
                    renames[position] = name
                }
                ArchiveConflictPlan(renames = renames)
            }
        }
    }

    /** [path], or the first free "name (1).ext" after it. */
    fun unique(path: String, taken: Set<String>): String {
        if (path !in taken) return path
        val dot = path.lastIndexOf('.')
        val slash = path.lastIndexOf('/')
        val hasExtension = dot > slash && dot >= 0
        val base = if (hasExtension) path.substring(0, dot) else path
        val extension = if (hasExtension) path.substring(dot) else ""
        var number = 1
        while (true) {
            val candidate = base + " (" + number + ")" + extension
            if (candidate !in taken) return candidate
            number++
        }
    }
}
