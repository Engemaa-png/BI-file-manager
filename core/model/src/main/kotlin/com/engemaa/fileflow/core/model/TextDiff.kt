package com.engemaa.fileflow.core.model

/** What happened to one line between two versions of a file. */
enum class DiffKind { SAME, ADDED, REMOVED }

/** One line of a comparison. */
data class DiffLine(val kind: DiffKind, val text: String)

/**
 * A line-by-line comparison of two text files, and what it did not look at.
 *
 * The result is a normal edit script: lines that stayed, lines that only exist in
 * the second file, and lines that only exist in the first. It is deliberately
 * small: a file manager needs to show somebody what changed, not to merge
 * anything, so there is no three-way merge and no character-level highlighting.
 *
 * It also says how much of each file it read, because a comparison that stops and does not
 * say so is worse than one that refuses: "the two files are the same" about the first five
 * thousand lines of a longer file is a sentence he would trust and should not.
 */
/**
 * How strictly two lines are matched.
 *
 * He asked for the choice: catch a difference that is only capitals or only spaces, or match
 * literally. What the screen shows is always the line as it is written; the strictness only
 * decides whether two lines that read the same count as the same line.
 */
enum class DiffStrictness {
    /** A line matches only itself, character for character. */
    LITERAL,

    /** Case and runs of spaces are ignored when deciding whether two lines match. */
    LOOSE,
    ;

    /** What a line is compared as. */
    fun key(line: String): String = when (this) {
        LITERAL -> line
        LOOSE -> line.trim().replace(WHITESPACE, " ").lowercase()
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}

object TextDiff {

    /**
     * Lines compared on each side before the rest is left alone.
     *
     * This used to be 1500, which is short enough that an ordinary log or a long source file
     * ran into it. What keeps a bigger number affordable is not the table but the trimming
     * below: the identical head and tail of two files are never put into it.
     */
    const val MAX_LINES = 5000

    /** Above this many cells the middle is shown as a block rather than aligned line by line. */
    private const val MAX_CELLS = 4_000_000

    /** A comparison: the lines, and how much of each file went into it. */
    data class Report(
        val lines: List<DiffLine>,
        /** How many lines each file has in all. */
        val firstTotal: Int,
        val secondTotal: Int,
        /** How many lines of each file were compared. */
        val firstCompared: Int,
        val secondCompared: Int,
    ) {
        val firstPartial: Boolean get() = firstCompared < firstTotal
        val secondPartial: Boolean get() = secondCompared < secondTotal

        /** True when a part of at least one file was never looked at. */
        val partial: Boolean get() = firstPartial || secondPartial

        val changed: Int get() = lines.count { it.kind != DiffKind.SAME }
    }

    fun compare(
        before: String,
        after: String,
        strictness: DiffStrictness = DiffStrictness.LITERAL,
    ): Report {
        // An empty file has no lines at all; splitting it would give one empty
        // line and show a change that is not there.
        val firstAll = linesOf(before)
        val secondAll = linesOf(after)
        val first = firstAll.take(MAX_LINES)
        val second = secondAll.take(MAX_LINES)

        // The lines both files start with, and the lines both end with, cannot differ, so
        // they are taken as they are instead of going into the table. Two long files that
        // differ in the middle are then cheap however long they are.
        val firstKeys = first.map { strictness.key(it) }
        val secondKeys = second.map { strictness.key(it) }
        var head = 0
        while (head < first.size && head < second.size && firstKeys[head] == secondKeys[head]) head++
        var tail = 0
        while (tail < first.size - head && tail < second.size - head &&
            firstKeys[first.size - 1 - tail] == secondKeys[second.size - 1 - tail]
        ) {
            tail++
        }

        val firstMiddle = first.subList(head, first.size - tail)
        val secondMiddle = second.subList(head, second.size - tail)
        val middle = if (firstMiddle.size.toLong() * secondMiddle.size.toLong() > MAX_CELLS) {
            // Too big to align line by line on a phone: the two middles are shown as a block
            // that went and a block that came, which is still true, only coarser.
            firstMiddle.map { DiffLine(DiffKind.REMOVED, it) } +
                secondMiddle.map { DiffLine(DiffKind.ADDED, it) }
        } else {
            align(
                firstMiddle,
                secondMiddle,
                firstKeys.subList(head, first.size - tail),
                secondKeys.subList(head, second.size - tail),
            )
        }

        val lines = ArrayList<DiffLine>(head + middle.size + tail)
        first.subList(0, head).forEach { lines += DiffLine(DiffKind.SAME, it) }
        lines += middle
        first.subList(first.size - tail, first.size).forEach {
            lines += DiffLine(DiffKind.SAME, it)
        }
        return Report(
            lines = lines,
            firstTotal = firstAll.size,
            secondTotal = secondAll.size,
            firstCompared = first.size,
            secondCompared = second.size,
        )
    }

    /** The longest common subsequence of two lists, walked out as an edit script. */
    private fun align(
        first: List<String>,
        second: List<String>,
        firstKeys: List<String>,
        secondKeys: List<String>,
    ): List<DiffLine> {
        val table = Array(first.size + 1) { IntArray(second.size + 1) }
        for (i in first.indices.reversed()) {
            for (j in second.indices.reversed()) {
                table[i][j] = if (firstKeys[i] == secondKeys[j]) {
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
            if (firstKeys[i] == secondKeys[j]) {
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

    /** True when the two texts hold the same characters. */
    fun isIdentical(before: String, after: String): Boolean = before == after
}
