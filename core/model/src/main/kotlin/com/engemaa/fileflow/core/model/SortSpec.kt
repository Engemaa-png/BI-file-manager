package com.engemaa.fileflow.core.model

enum class SortField { NAME, SIZE, TYPE, MODIFIED, MANUAL }

enum class SortDirection { ASCENDING, DESCENDING }

/**
 * Where folders sit in a list.
 *
 * He asked to choose: folders above the files, files above the folders, or both mixed in the
 * order the sort gives them.
 */
enum class FolderOrder { FOLDERS_FIRST, FILES_FIRST, MIXED }

data class SortSpec(
    val field: SortField = SortField.NAME,
    val direction: SortDirection = SortDirection.ASCENDING,
    /** Where folders sit, chosen in Settings. */
    val folders: FolderOrder = FolderOrder.FOLDERS_FIRST,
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
        directoriesFirst: Boolean = spec.folders == FolderOrder.FOLDERS_FIRST,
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

        // Mixed, or a caller that asked for no grouping at all: the sort alone decides, so a
        // folder sits where its name puts it. Files first is a grouping, not the absence of
        // one, so it is not covered by this.
        if (spec.folders == FolderOrder.MIXED || !directoriesFirst && spec.folders == FolderOrder.FOLDERS_FIRST) {
            return files.sortedWith(byField)
        }

        val groupOrder = Comparator<StorageFile> { a, b ->
            when {
                a.isDirectory == b.isDirectory -> 0
                // One comparator, pointing the way he chose.
                (a.isDirectory == (spec.folders == FolderOrder.FOLDERS_FIRST)) -> -1
                else -> 1
            }
        }
        return files.sortedWith(groupOrder.then(byField))
    }
}
