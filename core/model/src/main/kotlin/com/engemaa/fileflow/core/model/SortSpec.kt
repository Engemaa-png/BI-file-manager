package com.engemaa.fileflow.core.model

enum class SortField { NAME, SIZE, TYPE, MODIFIED, MANUAL }

enum class SortDirection { ASCENDING, DESCENDING }

data class SortSpec(
    val field: SortField = SortField.NAME,
    val direction: SortDirection = SortDirection.ASCENDING,
) {
    fun toggled(): SortSpec = copy(
        direction = if (direction == SortDirection.ASCENDING) {
            SortDirection.DESCENDING
        } else {
            SortDirection.ASCENDING
        },
    )
}

/**
 * Pure sorting so it can be tested without Android. Folders stay above files
 * when [directoriesFirst] is on, in both directions, which is what file
 * managers do and what people expect.
 */
object FileSorter {

    fun sort(
        files: List<StorageFile>,
        spec: SortSpec,
        directoriesFirst: Boolean = true,
    ): List<StorageFile> {
        val primary: Comparator<StorageFile> = when (spec.field) {
            SortField.NAME -> Comparator { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
            SortField.SIZE -> Comparator { a, b -> (a.size ?: -1L).compareTo(b.size ?: -1L) }
            SortField.TYPE -> Comparator { a, b -> a.extension.compareTo(b.extension, ignoreCase = true) }
            SortField.MODIFIED -> Comparator { a, b -> (a.modifiedAt ?: -1L).compareTo(b.modifiedAt ?: -1L) }
            // Manual order lives with the screen, not here: the sorter cannot
            // know an arrangement it was never told about.
            SortField.MANUAL -> Comparator { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
        }
        val ordered = if (spec.direction == SortDirection.DESCENDING) primary.reversed() else primary
        val tieBreak = Comparator<StorageFile> { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
        val byField = ordered.then(tieBreak)

        if (!directoriesFirst) return files.sortedWith(byField)

        val foldersFirst = Comparator<StorageFile> { a, b ->
            when {
                a.isDirectory == b.isDirectory -> 0
                a.isDirectory -> -1
                else -> 1
            }
        }
        return files.sortedWith(foldersFirst.then(byField))
    }
}
