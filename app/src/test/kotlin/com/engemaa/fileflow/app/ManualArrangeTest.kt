package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.model.SortField
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import com.engemaa.fileflow.feature.browser.BrowserViewModel
import com.engemaa.fileflow.feature.browser.ports.ArchiveBridge
import com.engemaa.fileflow.core.archive.ZipSink
import com.engemaa.fileflow.core.archive.ZipSource
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Dragging rows in the manual arrangement.
 *
 * Reported from the phone as rows jumping about. The list always shows folders first and
 * files below them, so dragging a folder down among the files (or a file up among the
 * folders) put it somewhere the list could not show, and it snapped straight back. A drop
 * now lands in the item's own group, and the arrangement is saved for the whole folder
 * rather than only for the rows on screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ManualArrangeTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var viewModel: BrowserViewModel
    private lateinit var root: File

    private val noArchive = object : ArchiveBridge {
        override fun sink(destinationFolderId: String): ZipSink = error("not used here")
        override suspend fun sources(files: List<StorageFile>): List<ZipSource> = emptyList()
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        root = folder.newFolder("internal")
        // Two folders and two files, so the two groups the list shows are both there.
        File(root, "Alpha").mkdirs()
        File(root, "Beta").mkdirs()
        File(root, "one.txt").writeText("1")
        File(root, "two.txt").writeText("2")
        val provider = FileSystemStorageProvider(context, "test.files")
        viewModel = BrowserViewModel(
            provider = provider,
            engine = FileOperationEngine(provider),
            archiveBridge = noArchive,
            rootFolderId = root.absolutePath,
            rootFolderName = "Internal storage",
        )
        viewModel.openFolderById(root.absolutePath, "Internal storage")
        awaitItems(4)
        viewModel.setSortField(SortField.MANUAL)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun names(): List<String> = viewModel.state.value.visibleItems.map { it.name }

    @Test
    fun `a folder dragged down among the files stays with the folders`() = runTest {
        val before = names()
        // Alpha is the first row; the last row is a file. The drop cannot go there.
        viewModel.moveItem(0, before.lastIndex)

        assertEquals("folders stay above files: " + names(), listOf("Beta", "Alpha"), names().take(2))
        assertEquals("files keep their order: " + names(), listOf("one.txt", "two.txt"), names().drop(2))
    }

    @Test
    fun `a file dragged up among the folders stays with the files`() = runTest {
        val before = names()
        val two = before.indexOf("two.txt")
        viewModel.moveItem(two, 0)

        assertEquals("folders are untouched: " + names(), listOf("Alpha", "Beta"), names().take(2))
        assertEquals(
            "the file is first among the files: " + names(),
            listOf("two.txt", "one.txt"),
            names().drop(2),
        )
    }

    @Test
    fun `two files swap places`() = runTest {
        val before = names()
        val one = before.indexOf("one.txt")
        val two = before.indexOf("two.txt")
        viewModel.moveItem(one, two)

        assertEquals(listOf("two.txt", "one.txt"), names().drop(2))
    }

    private fun awaitItems(count: Int) {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            if (viewModel.state.value.items.size >= count) return
            Thread.sleep(20)
        }
        throw AssertionError(
            "expected " + count + " items, got " + viewModel.state.value.items.map { it.name } +
                "; message: " + viewModel.state.value.message,
        )
    }
}
