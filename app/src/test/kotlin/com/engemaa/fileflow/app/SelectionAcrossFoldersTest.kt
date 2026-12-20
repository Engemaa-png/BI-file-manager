package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.archive.ZipSink
import com.engemaa.fileflow.core.archive.ZipSource
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import com.engemaa.fileflow.feature.browser.BrowserViewModel
import com.engemaa.fileflow.feature.browser.ports.ArchiveBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A selection that is not one folder's.
 *
 * He asked to keep picking while he moves between folders, to see a list of what he picked
 * with the folder each item is in, and to drop one item from that list. Because the files
 * then come from different folders, the two things that can happen in between are tested
 * too: a file another app removed, and a file that moved.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SelectionAcrossFoldersTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var viewModel: BrowserViewModel
    private lateinit var root: File
    private lateinit var first: File
    private lateinit var second: File

    private val noArchive = object : ArchiveBridge {
        override fun sink(destinationFolderId: String): ZipSink = error("not used here")
        override suspend fun sources(files: List<StorageFile>): List<ZipSource> = emptyList()
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        root = folder.newFolder("internal")
        first = File(root, "First").apply { mkdirs() }
        second = File(root, "Second").apply { mkdirs() }
        File(first, "one.txt").writeText("1")
        File(second, "two.txt").writeText("2")
        val provider = FileSystemStorageProvider(context, "test.files")
        viewModel = BrowserViewModel(
            provider = provider,
            engine = FileOperationEngine(provider),
            archiveBridge = noArchive,
            rootFolderId = root.absolutePath,
            rootFolderName = "Internal storage",
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun open(dir: File) {
        // From the root every time, the way going back and into another folder works: a
        // folder is not under its sibling. Each step is waited for, so two loads in flight
        // cannot race each other on a loaded machine.
        viewModel.openFolderById(root.absolutePath, "Internal storage")
        awaitCondition("the root is open") { viewModel.state.value.folderId == root.absolutePath }
        viewModel.openFolderById(dir.absolutePath, dir.name)
        awaitCondition("the folder is open: " + dir.name) { viewModel.state.value.folderId == dir.absolutePath }
        awaitCondition("its rows are there") { viewModel.state.value.items.isNotEmpty() }
    }

    private fun pick(name: String) {
        val file = viewModel.state.value.items.first { it.name == name }
        viewModel.toggleSelection(file)
    }

    @Test
    fun `picking in one folder and going to another keeps both`() = runTest {
        open(first)
        pick("one.txt")
        assertEquals(1, viewModel.state.value.picked.size)

        open(second)
        assertEquals(
            "the pick survives the move: " + viewModel.state.value.picked.keys,
            1,
            viewModel.state.value.picked.size,
        )
        pick("two.txt")

        assertEquals(
            "both are picked: " + viewModel.state.value.selectedFiles.map { it.name },
            listOf("one.txt", "two.txt"),
            viewModel.state.value.selectedFiles.map { it.name },
        )
        assertEquals(
            "each knows the folder it came from: " +
                viewModel.state.value.picked.values.map { it.folderPath },
            listOf("Internal storage / First", "Internal storage / Second"),
            viewModel.state.value.picked.values.map { it.folderPath },
        )
    }

    @Test
    fun `deleting a selection that spans folders removes both files`() = runTest {
        open(first)
        pick("one.txt")
        open(second)
        pick("two.txt")

        awaitCondition("the folder read has finished") { !viewModel.state.value.isBusy }
        viewModel.delete(viewModel.state.value.selectedFiles)

        awaitCondition("the first file is gone") { !File(first, "one.txt").exists() }
        awaitCondition("the second file is gone") { !File(second, "two.txt").exists() }
        awaitCondition("the selection is cleared") { viewModel.state.value.picked.isEmpty() }
    }

    @Test
    fun `one item can be taken out of the selection from the list`() = runTest {
        open(first)
        pick("one.txt")
        open(second)
        pick("two.txt")

        val one = viewModel.state.value.picked.values.first { it.file.name == "one.txt" }
        viewModel.removeFromSelection(one.file.id)

        assertEquals(
            "only the other is left: " + viewModel.state.value.selectedFiles.map { it.name },
            listOf("two.txt"),
            viewModel.state.value.selectedFiles.map { it.name },
        )
        assertTrue("the file itself is untouched", File(first, "one.txt").exists())
    }

    @Test
    fun `a picked file another app deleted is left out and said so`() = runTest {
        open(first)
        pick("one.txt")
        open(second)
        pick("two.txt")

        // Another app removes the first file while it sits in the selection.
        assertTrue(File(first, "one.txt").delete())

        awaitCondition("the folder read has finished") { !viewModel.state.value.isBusy }
        viewModel.delete(viewModel.state.value.selectedFiles)

        awaitCondition("the file that is still there goes") { !File(second, "two.txt").exists() }
        val message = viewModel.state.value.message
        assertTrue(
            "the message says one had gone: " + message,
            message?.saysCount(
                com.engemaa.fileflow.feature.browser.R.plurals.msg_delete_already_gone,
                1,
            ) == true,
        )
        assertFalse("nothing is left picked", viewModel.state.value.picked.isNotEmpty())
    }

    @Test
    fun `a picked file that moved is left alone and said to have gone`() = runTest {
        open(first)
        pick("one.txt")
        open(second)
        pick("two.txt")

        // Another app moves the first file into the other folder. This storage names a file
        // by its path, so the pick can no longer find it: it is left alone and reported
        // rather than deleting whatever is at a path that has been reused.
        val moved = File(second, "one.txt")
        assertTrue(File(first, "one.txt").renameTo(moved))

        awaitCondition("the folder read has finished") { !viewModel.state.value.isBusy }
        viewModel.delete(viewModel.state.value.selectedFiles)

        awaitCondition("the file that is still where it was picked goes") {
            !File(second, "two.txt").exists()
        }
        assertTrue("the moved file is not touched", moved.exists())
        val message = viewModel.state.value.message
        assertTrue(
            "the message says one had gone: " + message,
            message?.saysCount(
                com.engemaa.fileflow.feature.browser.R.plurals.msg_delete_already_gone,
                1,
            ) == true,
        )
    }

    private fun awaitCondition(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError(
            what + ". Picked: " + viewModel.state.value.picked.keys +
                "; message: " + viewModel.state.value.message +
                "; first: " + first.list()?.joinToString().orEmpty() +
                "; second: " + second.list()?.joinToString().orEmpty(),
        )
    }
}
