package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A long folder is handed over in pieces.
 *
 * Reported from the phone: opening a long folder showed an empty screen while it worked.
 * The device provider read the whole folder in one call, so nothing was on screen until the
 * last entry had been described. It now hands over a piece at a time, and only the last
 * piece is marked as the last, which is what stops the "still reading" bar too early.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FolderBatchingTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val provider = FileSystemStorageProvider(context, "test.files")

    @Test
    fun `a long folder arrives in more than one piece, and only the last is marked last`() =
        runBlocking {
            val root = folder.newFolder("long")
            val count = FileSystemStorageProvider.BATCH_SIZE + 25
            (1..count).forEach { File(root, "file-" + it + ".txt").writeText("x") }

            val batches = mutableListOf<Pair<Int, Boolean>>()
            val seen = mutableListOf<StorageFile>()
            provider.listInBatches(root.absolutePath) { items, last ->
                batches += items.size to last
                seen += items
            }

            assertEquals("two pieces", 2, batches.size)
            assertEquals(FileSystemStorageProvider.BATCH_SIZE, batches.first().first)
            assertEquals(false, batches.first().second)
            assertEquals(25, batches.last().first)
            assertTrue("the last piece says it is the last", batches.last().second)
            assertEquals("every entry exactly once", count, seen.size)
        }

    @Test
    fun `a short folder arrives in one piece that is the last`() = runBlocking {
        val root = folder.newFolder("short")
        File(root, "one.txt").writeText("x")

        val batches = mutableListOf<Pair<Int, Boolean>>()
        provider.listInBatches(root.absolutePath) { items, last -> batches += items.size to last }

        assertEquals(listOf(1 to true), batches)
    }

    @Test
    fun `an empty folder still says it is finished`() = runBlocking {
        val root = folder.newFolder("empty")

        val batches = mutableListOf<Pair<Int, Boolean>>()
        provider.listInBatches(root.absolutePath) { items, last -> batches += items.size to last }

        assertEquals(listOf(0 to true), batches)
    }

    @Test
    fun `the pieces together are the same as reading the folder in one call`() = runBlocking {
        val root = folder.newFolder("same")
        val count = FileSystemStorageProvider.BATCH_SIZE + 3
        (1..count).forEach { index -> File(root, "n" + index).writeText("x") }

        val batched = mutableListOf<StorageFile>()
        provider.listInBatches(root.absolutePath) { items: List<StorageFile>, _: Boolean ->
            batched += items
        }
        val once = provider.list(root.absolutePath)

        assertEquals(once.map { it.id }.sorted(), batched.map { it.id }.sorted())
        assertEquals(
            once.map { it.size ?: -1L }.sorted(),
            batched.map { it.size ?: -1L }.sorted(),
        )
    }
}
