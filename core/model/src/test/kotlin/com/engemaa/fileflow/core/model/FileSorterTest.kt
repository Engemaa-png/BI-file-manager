package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FileSorterTest {

    private fun file(
        name: String,
        size: Long? = 0,
        modified: Long? = 0,
        directory: Boolean = false,
    ) = StorageFile(
        id = name,
        name = name,
        parentId = "root",
        isDirectory = directory,
        size = size,
        modifiedAt = modified,
        mimeType = null,
        providerId = "test",
    )

    private val items = listOf(
        file("beta.txt", size = 300, modified = 3),
        file("Alpha", directory = true, size = null, modified = 1),
        file("alpha.png", size = 100, modified = 2),
        file("gamma.zip", size = 200, modified = 4),
        file("zeta", directory = true, size = null, modified = 5),
    )

    private fun names(spec: SortSpec, directoriesFirst: Boolean = true) =
        FileSorter.sort(items, spec, directoriesFirst).map { it.name }

    @Test
    fun `name sort ignores case and keeps folders first`() {
        assertEquals(
            listOf("Alpha", "zeta", "alpha.png", "beta.txt", "gamma.zip"),
            names(SortSpec(SortField.NAME, SortDirection.ASCENDING)),
        )
    }

    @Test
    fun `descending name sort reverses files and keeps folders on top`() {
        assertEquals(
            listOf("zeta", "Alpha", "gamma.zip", "beta.txt", "alpha.png"),
            names(SortSpec(SortField.NAME, SortDirection.DESCENDING)),
        )
    }

    @Test
    fun `size sort uses -1 for unknown sizes`() {
        assertEquals(
            listOf("Alpha", "zeta", "alpha.png", "gamma.zip", "beta.txt"),
            names(SortSpec(SortField.SIZE, SortDirection.ASCENDING)),
        )
    }

    @Test
    fun `type sort groups by extension`() {
        assertEquals(
            listOf("Alpha", "zeta", "alpha.png", "beta.txt", "gamma.zip"),
            names(SortSpec(SortField.TYPE, SortDirection.ASCENDING)),
        )
    }

    @Test
    fun `modified sort follows timestamps`() {
        assertEquals(
            listOf("Alpha", "zeta", "alpha.png", "beta.txt", "gamma.zip"),
            names(SortSpec(SortField.MODIFIED, SortDirection.ASCENDING)),
        )
    }

    @Test
    fun `mixed order is used when folders are not pinned first`() {
        assertEquals(
            listOf("Alpha", "alpha.png", "beta.txt", "gamma.zip", "zeta"),
            names(SortSpec(SortField.NAME, SortDirection.ASCENDING), directoriesFirst = false),
        )
    }

    @Test
    fun `size sort groups folders first, then files by size`() {
        val mixed = listOf(
            file("b.txt", size = 200),
            file("a.txt", size = 100),
            file("Zeta", directory = true),
            file("Alpha", directory = true),
        )

        assertEquals(
            listOf("Alpha", "Zeta", "a.txt", "b.txt"),
            FileSorter.sort(mixed, SortSpec(SortField.SIZE, SortDirection.ASCENDING)).map { it.name },
        )
    }

    @Test
    fun `date sort groups folders first, then files by date`() {
        val mixed = listOf(
            file("old.txt", modified = 10),
            file("new.txt", modified = 30),
            file("Second", directory = true, modified = 20),
            file("First", directory = true, modified = 5),
        )

        assertEquals(
            listOf("First", "Second", "old.txt", "new.txt"),
            FileSorter.sort(mixed, SortSpec(SortField.MODIFIED, SortDirection.ASCENDING)).map { it.name },
        )
    }

    @Test
    fun `toggling flips the direction only`() {
        val spec = SortSpec(SortField.SIZE, SortDirection.ASCENDING)
        assertEquals(SortDirection.DESCENDING, spec.toggled().direction)
        assertEquals(SortField.SIZE, spec.toggled().field)
    }

    @Test
    fun `size formatting is readable`() {
        assertEquals(Numbers.withUnit("0 B"), formatSize(0))
        assertEquals(Numbers.withUnit("512 B"), formatSize(512))
        assertEquals(Numbers.withUnit("1.0 KB"), formatSize(1024))
        assertEquals(Numbers.withUnit("1.5 MB"), formatSize(1536L * 1024L))
        assertEquals("", formatSize(null))
    }
}
