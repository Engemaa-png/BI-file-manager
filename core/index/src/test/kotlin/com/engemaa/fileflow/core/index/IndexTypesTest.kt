package com.engemaa.fileflow.core.index

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The named kinds a group can be limited to.
 *
 * He asked for more types an index can hold. These are the names behind the chips, so a
 * person picks Photos rather than typing ten extensions.
 */
class IndexTypesTest {

    @Test
    fun `an extension is known by its kind, with or without a dot`() {
        assertEquals(IndexFileKind.PHOTOS, IndexTypes.of("jpg"))
        assertEquals(IndexFileKind.PHOTOS, IndexTypes.of(".JPG"))
        assertEquals(IndexFileKind.DOCUMENTS, IndexTypes.of("pdf"))
        assertEquals(IndexFileKind.APPS, IndexTypes.of("apk"))
        assertNull(IndexTypes.of(""))
        assertNull(IndexTypes.of("qqq"))
    }

    @Test
    fun `the chosen kinds give every extension they cover`() {
        val both = IndexTypes.extensionsOf(listOf(IndexFileKind.PHOTOS, IndexFileKind.APPS))
        assertTrue("jpg" in both)
        assertTrue("apk" in both)
        assertTrue("pdf" !in both)
    }

    @Test
    fun `a chip is chosen only when every one of its extensions is`() {
        assertEquals(
            setOf(IndexFileKind.APPS),
            IndexTypes.kindsCoveredBy(setOf("apk", "aab", "xapk", "apks", "pdf")),
        )
        assertTrue(IndexTypes.kindsCoveredBy(setOf("jpg")).isEmpty())
    }

    @Test
    fun `a group limited to photos holds photos and nothing else`() {
        val scope = IndexScope(
            kind = IndexScopeKind.EXTENSIONS,
            extensions = IndexTypes.extensionsOf(listOf(IndexFileKind.PHOTOS)),
        )
        val photo = IndexEntry(
            fileId = "a", providerId = "p", name = "a.jpg", folderId = "f",
            path = "f/a.jpg", isDirectory = false, sizeBytes = 1, modifiedAt = 0,
        )
        val note = photo.copy(fileId = "b", name = "b.txt", path = "f/b.txt")
        assertTrue(scope.covers(photo))
        assertTrue(!scope.covers(note))
    }
}
