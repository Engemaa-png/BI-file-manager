package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.model.StorageFile

/** One file, and what the operation would do to it. */
data class PlannedFile(
    val name: String,
    /** The line under the name: what happens to this one file, in his words. */
    val outcome: String,
    /**
     * Whether something already holds this name in the folder it is going to. Only then is
     * there a second file to compare it with, so only then is comparing offered.
     */
    val taken: Boolean = false,
)

/**
 * What an operation would do to each file, before it does anything.
 *
 * The dialogs used to say how many files were about to be touched, which is a number he
 * cannot check against anything. This works out the per-file answer instead, from the same
 * facts the operation itself uses: the destination's names, and the rule that a taken name
 * is made free by adding a number rather than by replacing what is there.
 */
object OperationPlan {

    /** How many files are listed one by one before the rest are counted instead. */
    const val SHOWN = 12

    /**
     * A copy or a move of [files] into a folder that already holds the names in [taken].
     *
     * Two picked files with the same name are handled in the order they were picked, so the
     * second one is told the number it will really get.
     */
    fun paste(
        files: List<StorageFile>,
        taken: Set<String>,
        moving: Boolean,
    ): List<PlannedFile> {
        val used = taken.toMutableSet()
        val verb = if (moving) "Moved" else "Copied"
        return files.map { file ->
            val wanted = file.name
            if (wanted !in used) {
                used += wanted
                PlannedFile(wanted, verb + " as it is", taken = false)
            } else {
                val free = freeName(wanted, used)
                used += free
                PlannedFile(
                    wanted,
                    verb + " as \"" + free + "\", because that name is already there",
                    taken = true,
                )
            }
        }
    }

    /** What deleting these files does: one line each, all of it final. */
    fun delete(files: List<StorageFile>): List<PlannedFile> = files.map { file ->
        PlannedFile(
            file.name,
            if (file.isDirectory) "Deleted with everything inside it" else "Deleted for good",
        )
    }

    /**
     * The first free name: "note (1).txt", then "note (2).txt".
     *
     * A folder's name has no dot to keep, so the number goes on the end of the whole name.
     */
    fun freeName(name: String, used: Set<String>): String {
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ending = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (true) {
            val candidate = stem + " (" + index + ")" + ending
            if (candidate !in used) return candidate
            index++
        }
    }
}
