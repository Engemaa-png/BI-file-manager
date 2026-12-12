package com.engemaa.fileflow.core.model

/** One file and the name it would get. */
data class RenameStep(
    val file: StorageFile,
    val newName: String,
    val problem: String? = null,
)

/**
 * Batch renaming by pattern.
 *
 * The pattern is plain text with three placeholders, because anything more
 * complicated is a scripting language and this is a file manager:
 *
 * - `{name}` the file's name without its extension
 * - `{ext}` its extension without the dot, empty when it has none
 * - `{n}` a counter, starting at [BatchRename.DEFAULT_START]
 *
 * Every step is worked out before anything is renamed, so the preview shows
 * exactly what will happen and a clash is caught before a single file moves.
 */
object BatchRename {

    const val DEFAULT_START = 1
    const val MAX_LENGTH = FileNames.MAX_LENGTH

    /** Applies [pattern] to [files] and reports a problem per step where there is one. */
    fun plan(
        files: List<StorageFile>,
        pattern: String,
        start: Int = DEFAULT_START,
        padding: Int = 1,
    ): List<RenameStep> {
        val steps = files.mapIndexed { index, file ->
            val counter = start + index
            val number = counter.toString().padStart(padding.coerceIn(1, 6), '0')
            val base = FileNames.baseName(file.name, file.isDirectory)
            val extension = FileNames.extensionOf(file.name, file.isDirectory)
            val replaced = pattern
                .replace("{name}", base)
                .replace("{ext}", extension)
                .replace("{n}", number)
                .trim()
            val newName = if (file.isDirectory || extension.isEmpty() || replaced.endsWith("." + extension)) {
                replaced
            } else {
                replaced + "." + extension
            }
            val problem = when {
                replaced.isEmpty() -> "The pattern leaves this name empty."
                !FileNames.isValid(newName) -> "That is not a usable file name."
                newName.length > MAX_LENGTH -> "That name is too long."
                else -> null
            }
            RenameStep(file = file, newName = newName, problem = problem)
        }

        // Two files asking for the same name would overwrite each other.
        val duplicates = steps
            .filter { it.problem == null }
            .groupBy { it.newName.lowercase() }
            .filterValues { it.size > 1 }
            .keys
        return steps.map { step ->
            if (step.problem == null && step.newName.lowercase() in duplicates) {
                step.copy(problem = "Another file would get the same name.")
            } else {
                step
            }
        }
    }

    /** True when every step can be applied. */
    fun canApply(steps: List<RenameStep>): Boolean =
        steps.isNotEmpty() && steps.all { it.problem == null }

    /** The steps that would actually change something. */
    fun changes(steps: List<RenameStep>): List<RenameStep> =
        steps.filter { it.problem == null && it.newName != it.file.name }
}
