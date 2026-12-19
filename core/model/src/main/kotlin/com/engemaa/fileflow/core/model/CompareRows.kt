package com.engemaa.fileflow.core.model

/**
 * The comparison as rows, one line of each file side by side.
 *
 * He asked for a reordering: the lines that are the same sit opposite each other, and the
 * rest go below. The panels on their own cannot do that, because each panel is that file's
 * own text and an added line has no line to face. A row is a pair, either side may be empty,
 * and lining the matches up is then a matter of order rather than of new machinery.
 */
object CompareRows {

    /** One row of the lined-up view: what the first file has here, and what the second has. */
    data class Row(
        val first: DiffLine?,
        val second: DiffLine?,
    ) {
        /** True when both sides hold the same line. */
        val matched: Boolean
            get() = first != null && second != null &&
                first.kind == DiffKind.SAME && second.kind == DiffKind.SAME
    }

    /**
     * Pairs the alignment into rows.
     *
     * A line both files have is one row with both sides filled. A line only one file has is a
     * row with the other side empty, which is what keeps a change readable: the line that went
     * and the line that came sit one above the other rather than in two columns that have
     * drifted apart.
     */
    fun rows(lines: List<DiffLine>): List<Row> {
        val rows = mutableListOf<Row>()
        lines.forEach { line ->
            when (line.kind) {
                DiffKind.SAME -> rows += Row(line, line)
                DiffKind.REMOVED -> rows += Row(line, null)
                DiffKind.ADDED -> rows += Row(null, line)
            }
        }
        return rows
    }

    /**
     * The same rows with every match first and the rest below, which is the order he asked
     * for. Within each half the original order is kept, so the two files still read forwards.
     */
    fun linedUp(lines: List<DiffLine>): List<Row> {
        val all = rows(lines)
        return all.filter { it.matched } + all.filterNot { it.matched }
    }
}
