package com.engemaa.fileflow.core.model

/** What happened to one line between two versions of a file. */
enum class DiffKind { SAME, ADDED, REMOVED }

/** One line of a comparison. */
data class DiffLine(val kind: DiffKind, val text: String)

/**
 * A line-by-line comparison of two text files.
 *
 * The result is a normal edit script: lines that stayed, lines that only exist in
 * the second file, and lines that only exist in the first. It is deliberately
 * small: a file manager needs to show somebody what changed, not to merge
 * anything, so there is no three-way merge and no character-level highlighting.
 */
object TextDiff {

    /** Lines compared on each side before the answer is cut short. */
    const val MAX_LINES = 1500

    /** Above this many cells the comparison is skipped rather than computed. */
    private const val MAX_CELLS = 4_000_000

    fun compare(before: String, after: String): List<DiffLine> {
        // An empty file has no lines at all; splitting it would give one empty
        // line and show a change that is not there.
        val first = linesOf(before).take(MAX_LINES)
        val second = linesOf(after).take(MAX_LINES)
        if (first.size.toLong() * second.size.toLong() > MAX_CELLS) {
            return first.map { DiffLine(DiffKind.REMOVED, it) } +
                second.map { DiffLine(DiffKind.ADDED, it) }
        }

        // Longest common subsequence, built from the end so the walk can go
        // forward and emit lines in the order a person reads them.
        val table = Array(first.size + 1) { IntArray(second.size + 1) }
        for (i in first.indices.reversed()) {
            for (j in second.indices.reversed()) {
                table[i][j] = if (first[i] == second[j]) {
                    table[i + 1][j + 1] + 1
                } else {
                    maxOf(table[i + 1][j], table[i][j + 1])
                }
            }
        }

        val lines = mutableListOf<DiffLine>()
        var i = 0
        var j = 0
        while (i < first.size && j < second.size) {
            if (first[i] == second[j]) {
                lines += DiffLine(DiffKind.SAME, first[i])
                i++
                j++
            } else if (table[i + 1][j] >= table[i][j + 1]) {
                lines += DiffLine(DiffKind.REMOVED, first[i])
                i++
            } else {
                lines += DiffLine(DiffKind.ADDED, second[j])
                j++
            }
        }
        while (i < first.size) {
            lines += DiffLine(DiffKind.REMOVED, first[i])
            i++
        }
        while (j < second.size) {
            lines += DiffLine(DiffKind.ADDED, second[j])
            j++
        }
        return lines
    }

    private fun linesOf(text: String): List<String> =
        if (text.isEmpty()) emptyList() else text.lines()

    /** True when the two texts hold the same lines in the same order. */
    fun isIdentical(before: String, after: String): Boolean = before == after
}
