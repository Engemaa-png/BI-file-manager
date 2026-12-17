package com.engemaa.fileflow.core.bin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.describe

class BinTest {

    private fun item(
        id: String = "one",
        name: String = "photo.jpg",
        deletedAt: Long = 1_000_000L,
        originalBytes: Long = 2_000L,
        storedBytes: Long = 1_000L,
        storage: BinStorage = BinStorage.STORED,
        trigger: BinTrigger = BinTrigger.DELETE,
    ) = BinItem(
        id = id,
        name = name,
        originalFolderId = "folder",
        originalPath = "Downloads/" + name,
        kind = BinKind.FILE,
        deletedAt = deletedAt,
        originalBytes = originalBytes,
        storedBytes = storedBytes,
        storage = storage,
        trigger = trigger,
    )

    @Test
    fun `the bin starts off, and a delete goes to it once it is on`() {
        assertFalse(BinPolicy().keeps(BinTrigger.DELETE))
        assertTrue(BinPolicy(enabled = true).keeps(BinTrigger.DELETE))
    }

    @Test
    fun `a delete goes to the bin when the bin is on`() {
        assertTrue(BinPolicy(enabled = true).keeps(BinTrigger.DELETE))
        assertFalse(BinPolicy(enabled = false).keeps(BinTrigger.DELETE))
    }

    @Test
    fun `a cut and an edit only count when their switches are on`() {
        val plain = BinPolicy(enabled = true)
        assertFalse(plain.keeps(BinTrigger.CUT))
        assertFalse(plain.keeps(BinTrigger.EDIT))

        val both = plain.copy(cutCountsAsDelete = true, editCountsAsDelete = true)
        assertTrue(both.keeps(BinTrigger.CUT))
        assertTrue(both.keeps(BinTrigger.EDIT))
    }

    @Test
    fun `switching the bin off switches every kind off, whatever the other switches say`() {
        val off = BinPolicy(enabled = false, cutCountsAsDelete = true, editCountsAsDelete = true)

        BinTrigger.entries.forEach { trigger -> assertFalse(off.keeps(trigger)) }
    }

    @Test
    fun `already compressed kinds are not worth deflating`() {
        listOf("photo.jpg", "clip.mp4", "bundle.zip", "app.apk", "book.pdf").forEach { name ->
            val extension = name.substringAfterLast('.')
            assertFalse(name, BinCompression.worthTrying(extension, 10L * 1024L * 1024L))
        }
    }

    @Test
    fun `a text file is worth trying, and a tiny file is not`() {
        assertTrue(BinCompression.worthTrying("txt", 100_000L))
        assertTrue(BinCompression.worthTrying("csv", 100_000L))
        assertFalse(BinCompression.worthTrying("txt", BinCompression.SMALL_FILE_BYTES - 1))
    }

    @Test
    fun `a compression that did not shrink the file is thrown away`() {
        assertEquals(BinStorage.COMPRESSED, BinCompression.result(600L, 1_000L))
        assertEquals(BinStorage.STORED, BinCompression.result(1_000L, 1_000L))
        assertEquals(BinStorage.STORED, BinCompression.result(1_400L, 1_000L))
        assertEquals(BinStorage.STORED, BinCompression.result(0L, 1_000L))
    }

    @Test
    fun `the row carries the two sizes, so the screen can say what happened`() {
        val stored = item(storage = BinStorage.STORED)
        val compressed = item(
            storage = BinStorage.COMPRESSED,
            originalBytes = 2_000_000L,
            storedBytes = 500_000L,
        )

        val storedRow = BinRows.describe(stored, fileStillThere = true)
        assertEquals(BinStorage.STORED, storedRow.storage)
        assertEquals(2_000L, storedRow.originalBytes)

        val compressedRow = BinRows.describe(compressed, fileStillThere = true)
        assertEquals(BinStorage.COMPRESSED, compressedRow.storage)
        assertEquals(2_000_000L, compressedRow.originalBytes)
        assertEquals(500_000L, compressedRow.storedBytes)
    }

    @Test
    fun `items older than the period expire and newer ones stay`() {
        val policy = BinPolicy(retentionDays = 7)
        val old = item(id = "old", deletedAt = 0L)
        val fresh = item(id = "fresh", deletedAt = 6L * BinPolicy.MILLIS_PER_DAY)
        val now = 8L * BinPolicy.MILLIS_PER_DAY

        val expired = BinRetention.expired(listOf(old, fresh), now, policy)

        assertEquals(listOf("old"), expired.map { it.id })
    }

    @Test
    fun `a period of zero keeps everything until it is emptied`() {
        val policy = BinPolicy(retentionDays = 0)
        val ancient = item(deletedAt = 0L)

        assertNull(BinRetention.expiryOf(ancient, policy))
        assertTrue(BinRetention.expired(listOf(ancient), Long.MAX_VALUE / 2, policy).isEmpty())
    }

    @Test
    fun `the bin line carries the count, the size and the period, for the screen to word`() {
        val policy = BinPolicy(retentionDays = 3)
        val items = listOf(
            item(id = "a", storedBytes = 1_500_000L),
            item(id = "b", storedBytes = 500_000L),
        )

        val facts = BinRetention.facts(items, policy)

        assertEquals(2, facts.count)
        assertEquals(2_000_000L, facts.heldBytes)
        assertEquals(3, facts.retentionDays)
        assertEquals(0, BinRetention.facts(emptyList(), policy).count)
    }
}
