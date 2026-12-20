package com.engemaa.fileflow.core.model

/** One file and the name it would get. */
data class RenameStep(
    val file: StorageFile,
    val newName: String,
    val problem: PatternProblem? = null,
)

/**
 * Batch renaming by pattern.
 *
 * The pattern is the little language in [RenamePattern]: text with blocks in it, and the
 * blocks hold commands. `{name}`, `{ext}` and `{n}` still mean what they always meant, so a
 * pattern he saved before the language existed keeps working.
 *
 * Every step is worked out before anything is renamed, so the preview shows exactly what will
 * happen and a clash is caught before a single file moves. A pattern that does not parse
 * stops the whole thing: nothing is renamed while the pattern itself is wrong.
 */
object BatchRename {

    const val DEFAULT_START = 1
    const val MAX_LENGTH = FileNames.MAX_LENGTH

    /** A plan: what each file would be called, and what is wrong with the pattern itself. */
    data class Plan(
        val steps: List<RenameStep>,
        /** The pattern could not be understood, and why. */
        val patternProblem: PatternProblem? = null,
    )

    /** Applies [pattern] to [files] and reports a problem per step where there is one. */
    fun plan(
        files: List<StorageFile>,
        pattern: String,
        start: Int = DEFAULT_START,
        padding: Int = 1,
        textOf: RenamePattern.TextOf = RenamePattern.TextOf { null },
    ): Plan {
        val compiled = RenamePattern.parse(pattern).getOrElse { failure ->
            val problem = (failure as? PatternRefused)?.problem ?: PatternProblem.BadValueStart(0)
            return Plan(
                steps = files.map { RenameStep(it, it.name, problem = problem) },
                patternProblem = problem,
            )
        }
        val steps = files.mapIndexed { index, file ->
            val counter = (start + index).toLong()
            val built = RenamePattern.build(compiled, file, counter, padding, textOf)
            if (built.problem != null) {
                return@mapIndexed RenameStep(file, file.name, problem = built.problem)
            }
            val replaced = built.text.trim()
            val extension = FileNames.extensionOf(file.name, file.isDirectory)
            val newName = if (file.isDirectory || extension.isEmpty() || replaced.endsWith("." + extension)) {
                replaced
            } else {
                replaced + "." + extension
            }
            val problem = when {
                replaced.isEmpty() -> PatternProblem.NameWouldBeEmpty
                !FileNames.isValid(newName) -> PatternProblem.NameNotUsable
                newName.length > MAX_LENGTH -> PatternProblem.NameTooLong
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
        val checked = steps.map { step ->
            if (step.problem == null && step.newName.lowercase() in duplicates) {
                step.copy(problem = PatternProblem.NameWouldRepeat)
            } else {
                step
            }
        }
        return Plan(checked)
    }

    /** True when every step can be applied. */
    fun canApply(steps: List<RenameStep>): Boolean =
        steps.isNotEmpty() && steps.all { it.problem == null }

    /** The steps that would actually change something. */
    fun changes(steps: List<RenameStep>): List<RenameStep> =
        steps.filter { it.problem == null && it.newName != it.file.name }
}
