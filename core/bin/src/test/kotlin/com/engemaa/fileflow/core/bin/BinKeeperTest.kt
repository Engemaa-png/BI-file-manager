package com.engemaa.fileflow.core.bin

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.back
import com.engemaa.fileflow.app.describe
import com.engemaa.fileflow.app.read

class BinKeeperTest {

    /** In-memory payloads, so the keeper can be tested without touching a disk. */
    private class MemoryPayloads : BinPayloads {
        val stored = LinkedHashMap<String, ByteArray>()
        var scratchCount = 0

        override fun scratch(write: (OutputStream) -> Unit): BinScratch {
            scratchCount++
            val bytes = ByteArrayOutputStream()
            write(bytes)
            val content = bytes.toByteArray()
            return object : BinScratch {
                override val bytes: Long = content.size.toLong()

                override fun keepAs(id: String) {
                    stored[id] = content
                }

                override fun discard() = Unit
            }
        }

        override fun read(id: String): InputStream =
            ByteArrayInputStream(stored[id] ?: ByteArray(0))

        override fun removePayload(id: String): Boolean = stored.remove(id) != null
    }

    private class MemoryIndex : BinIndex {
        val items = LinkedHashMap<String, BinItem>()

        override fun add(item: BinItem) {
            items[item.id] = item
        }

        override fun all(): List<BinItem> = items.values.toList()

        override fun removeEntry(id: String): Boolean = items.remove(id) != null
    }

    private val payloads = MemoryPayloads()
    private val index = MemoryIndex()
    private var clock = 1_000L

    // The bin starts off, so every test that expects it to hold something has to
    // switch it on explicitly. That is the same thing the settings screen does.
    private fun keeper(policy: BinPolicy = BinPolicy(enabled = true)) = BinKeeper(
        index = index,
        payloads = payloads,
        policy = policy,
        now = { clock },
        newId = { "id-" + (index.items.size + payloads.scratchCount) },
    )

    private val text = "the quick brown fox jumps over the lazy dog. ".repeat(200)

    @Test
    fun `a delete is kept, and the content comes back unchanged`() {
        val bin = keeper()

        val outcome = bin.keep(
            name = "notes.txt",
            originalFolderId = "folder",
            originalPath = "Downloads/notes.txt",
            kind = BinKind.FILE,
            originalBytes = text.length.toLong(),
            trigger = BinTrigger.DELETE,
        ) { output -> output.write(text.toByteArray()) }

        assertTrue(outcome is BinOutcome.Kept)
        val item = (outcome as BinOutcome.Kept).item
        assertEquals(BinTrigger.DELETE, item.trigger)
        assertEquals(BinStorage.COMPRESSED, item.storage)
        assertTrue("a repetitive text file should shrink", item.storedBytes < item.originalBytes)

        val restored = ByteArrayOutputStream()
        bin.restore(item.id) { input -> input.copyTo(restored) }
        assertEquals(text, restored.toString(Charsets.UTF_8))
    }

    @Test
    fun `a kind that is already compressed is stored as it is, and says so`() {
        val bin = keeper()
        val bytes = ByteArray(20_000) { (it % 251).toByte() }

        val outcome = bin.keep(
            name = "photo.jpg",
            originalFolderId = "folder",
            originalPath = "DCIM/photo.jpg",
            kind = BinKind.FILE,
            originalBytes = bytes.size.toLong(),
            trigger = BinTrigger.DELETE,
        ) { output -> output.write(bytes) }

        val item = (outcome as BinOutcome.Kept).item
        assertEquals(BinStorage.STORED, item.storage)
        assertEquals(bytes.size.toLong(), item.storedBytes)
        assertEquals(BinStorage.STORED, BinRows.describe(item, fileStillThere = true).storage)

        val restored = ByteArrayOutputStream()
        bin.restore(item.id) { input -> input.copyTo(restored) }
        assertTrue(restored.toByteArray().contentEquals(bytes))
    }

    @Test
    fun `a compression that does not pay off is thrown away and the plain copy is kept`() {
        val bin = keeper()
        // Random bytes do not compress: the deflated copy is bigger.
        val bytes = java.util.Random(7).let { random -> ByteArray(30_000).also { random.nextBytes(it) } }

        val outcome = bin.keep(
            name = "blob.bin",
            originalFolderId = "folder",
            originalPath = "Downloads/blob.bin",
            kind = BinKind.FILE,
            originalBytes = bytes.size.toLong(),
            trigger = BinTrigger.DELETE,
        ) { output -> output.write(bytes) }

        val item = (outcome as BinOutcome.Kept).item
        assertEquals(BinStorage.STORED, item.storage)
        assertEquals(bytes.size.toLong(), item.storedBytes)

        val restored = ByteArrayOutputStream()
        bin.restore(item.id) { input -> input.copyTo(restored) }
        assertTrue(restored.toByteArray().contentEquals(bytes))
    }

    @Test
    fun `a cut or an edit is refused while its switch is off`() {
        val bin = keeper(BinPolicy(enabled = true, cutCountsAsDelete = false, editCountsAsDelete = false))

        listOf(BinTrigger.CUT, BinTrigger.EDIT).forEach { trigger ->
            val outcome = bin.keep(
                name = "notes.txt",
                originalFolderId = "folder",
                originalPath = "Downloads/notes.txt",
                kind = BinKind.FILE,
                originalBytes = 10L,
                trigger = trigger,
            ) { output -> output.write("hello".toByteArray()) }

            assertEquals(BinOutcome.NotKept, outcome)
        }
        assertTrue(index.items.isEmpty())
    }

    @Test
    fun `a folder is held as the archive of its contents the app hands over`() {
        val bin = keeper()
        // The app packs a folder into one archive before offering it, so the
        // keeper sees a folder as bytes like any other payload.
        val packed = "PK\u0003\u0004 pretend this is a zip".toByteArray()

        val outcome = bin.keep(
            name = "Photos",
            originalFolderId = "folder",
            originalPath = "DCIM/Photos",
            kind = BinKind.DIRECTORY,
            originalBytes = packed.size.toLong(),
            trigger = BinTrigger.DELETE,
        ) { output -> output.write(packed) }

        val item = (outcome as BinOutcome.Kept).item
        assertEquals(BinKind.DIRECTORY, item.kind)
        assertEquals(BinStorage.STORED, item.storage)
        assertEquals(packed.size.toLong(), item.storedBytes)

        val restored = ByteArrayOutputStream()
        bin.restore(item.id) { input -> input.copyTo(restored) }
        assertTrue(restored.toByteArray().contentEquals(packed))
    }

    @Test
    fun `dropping an item removes its content too`() {
        val bin = keeper()
        val outcome = bin.keep(
            name = "notes.txt",
            originalFolderId = "folder",
            originalPath = "Downloads/notes.txt",
            kind = BinKind.FILE,
            originalBytes = 10L,
            trigger = BinTrigger.DELETE,
        ) { output -> output.write("hello".toByteArray()) }
        val id = (outcome as BinOutcome.Kept).item.id

        assertTrue(bin.drop(id))

        assertTrue(index.items.isEmpty())
        assertTrue(payloads.stored.isEmpty())
        assertNull(bin.restore(id) { })
    }

    @Test
    fun `the sweep takes what is past the period and leaves the rest`() {
        val bin = keeper(BinPolicy(enabled = true, retentionDays = 7))
        val old = bin.keep(
            name = "old.txt",
            originalFolderId = "f",
            originalPath = "f/old.txt",
            kind = BinKind.FILE,
            originalBytes = 10L,
            trigger = BinTrigger.DELETE,
        ) { output -> output.write("old".toByteArray()) } as BinOutcome.Kept

        clock += 8L * BinPolicy.MILLIS_PER_DAY
        val fresh = bin.keep(
            name = "fresh.txt",
            originalFolderId = "f",
            originalPath = "f/fresh.txt",
            kind = BinKind.FILE,
            originalBytes = 10L,
            trigger = BinTrigger.DELETE,
        ) { output -> output.write("fresh".toByteArray()) } as BinOutcome.Kept

        val swept = bin.sweep()

        assertEquals(listOf(old.item.id), swept)
        assertEquals(listOf(fresh.item.id), bin.items().map { it.id })
    }

    @Test
    fun `a move or a rename keeps a note instead of a copy`() {
        val bin = keeper(BinPolicy(enabled = true, cutCountsAsDelete = true, editCountsAsDelete = true))
        val scratchesBefore = payloads.scratchCount

        val outcome = bin.keepReference(
            name = "report.txt",
            originalFolderId = "folder",
            originalPath = "Documents/report.txt",
            kind = BinKind.FILE,
            providerId = "filesystem",
            fileId = "file-7",
            pathNow = "Downloads/report.txt",
            trigger = BinTrigger.EDIT,
        )

        val item = (outcome as BinOutcome.Kept).item
        assertEquals(BinStorage.REFERENCE, item.storage)
        assertTrue(item.isReference)
        assertEquals(0L, item.storedBytes)
        assertEquals("file-7", item.referenceFileId)
        assertEquals("Downloads/report.txt", item.referencePath)
        assertEquals("nothing was copied", scratchesBefore, payloads.scratchCount)
        assertTrue("a note holds no bytes to restore", bin.restore(item.id) { } == null)
    }

    @Test
    fun `a note whose file is still there offers a restore, and one whose file is gone says so`() {
        val bin = keeper(BinPolicy(enabled = true, cutCountsAsDelete = true))
        val kept = bin.keepReference(
            name = "report.txt",
            originalFolderId = "folder",
            originalPath = "Documents/report.txt",
            kind = BinKind.FILE,
            providerId = "filesystem",
            fileId = "file-7",
            pathNow = "Downloads/report.txt",
            trigger = BinTrigger.CUT,
        ) as BinOutcome.Kept

        val there = BinRows.describe(kept.item, fileStillThere = true)
        assertTrue("a note whose file is still there can come back", there.canRestore)
        assertEquals("Downloads/report.txt", there.referencePath)

        val gone = BinRows.describe(kept.item, fileStillThere = false)
        assertFalse("a note whose file has gone cannot", gone.canRestore)
    }

    @Test
    fun `the newest item is listed first`() {
        val bin = keeper()
        val first = bin.keep(
            name = "a.txt",
            originalFolderId = "f",
            originalPath = "f/a.txt",
            kind = BinKind.FILE,
            originalBytes = 4L,
            trigger = BinTrigger.DELETE,
        ) { output -> output.write("aaaa".toByteArray()) } as BinOutcome.Kept
        clock += 1000
        val second = bin.keep(
            name = "b.txt",
            originalFolderId = "f",
            originalPath = "f/b.txt",
            kind = BinKind.FILE,
            originalBytes = 4L,
            trigger = BinTrigger.DELETE,
        ) { output -> output.write("bbbb".toByteArray()) } as BinOutcome.Kept

        assertEquals(listOf(second.item.id, first.item.id), bin.items().map { it.id })
    }
}
