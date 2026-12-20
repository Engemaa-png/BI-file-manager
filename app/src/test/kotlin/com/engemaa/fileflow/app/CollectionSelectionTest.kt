package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.archive.ZipSink
import com.engemaa.fileflow.core.archive.ZipSource
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import com.engemaa.fileflow.feature.browser.ports.ArchiveBridge
import com.engemaa.fileflow.feature.browser.BrowserViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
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
import com.engemaa.fileflow.app.data.CollectionStore
import com.engemaa.fileflow.feature.browser.Message

/**
 * Adding several selected files to a collection in one action.
 *
 * He had to add them one at a time: the picker only knew how to take the single file a
 * row's menu had handed it. The whole selection goes in now, and the selection is put
 * away afterwards because the job it was made for is done.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CollectionSelectionTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var store: CollectionStore
    private lateinit var viewModel: BrowserViewModel
    private lateinit var root: File

    private val noArchive = object : ArchiveBridge {
        override fun sink(destinationFolderId: String): ZipSink = error("not used here")
        override suspend fun sources(files: List<StorageFile>): List<ZipSource> = emptyList()
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context.deleteSharedPreferences("catfe_collections")
        root = folder.newFolder("internal")
        store = CollectionStore(context)
        val provider = FileSystemStorageProvider(context, "test.files")
        viewModel = BrowserViewModel(
            provider = provider,
            engine = FileOperationEngine(provider),
            archiveBridge = noArchive,
            collectionRepository = store,
            rootFolderId = root.absolutePath,
            rootFolderName = "Internal storage",
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `every selected file goes into the collection in one action`() = runTest {
        File(root, "one.txt").writeText("1")
        File(root, "two.txt").writeText("2")
        File(root, "three.txt").writeText("3")
        viewModel.createCollection("Batch")
        val collection = store.all().single()
        viewModel.refresh()
        awaitItems(3)

        viewModel.enterSelectionMode()
        viewModel.state.value.items.forEach { viewModel.toggleSelection(it) }
        assertEquals(3, viewModel.state.value.selection.size)

        viewModel.startAddSelectionToCollection()
        assertTrue(viewModel.state.value.addSelectionToCollection)

        viewModel.addToCollection(collection.id)

        assertEquals(
            listOf("one.txt", "three.txt", "two.txt"),
            store.all().single().entries.map { it.name }.sorted(),
        )
        assertFalse("the picker closes", viewModel.state.value.addSelectionToCollection)
        assertFalse("the selection is put away", viewModel.state.value.selectionMode)
        val said = viewModel.state.value.message
        assertTrue(
            "the message says what happened: " + said,
            said?.saysCount(
                com.engemaa.fileflow.feature.browser.R.plurals.msg_item_count,
                3,
            ) == true &&
                said.saysLine(
                    com.engemaa.fileflow.feature.browser.R.string.msg_added_to_named,
                ),
        )
    }

    @Test
    fun `nothing selected says so rather than opening an empty picker`() = runTest {
        viewModel.createCollection("Batch")
        viewModel.refresh()
        awaitItems(0)

        viewModel.startAddSelectionToCollection()

        assertFalse(viewModel.state.value.addSelectionToCollection)
        assertTrue(
            (viewModel.state.value.message as? Message.Words)?.id ==
                com.engemaa.fileflow.feature.browser.R.string.msg_choose_collection_items,
        )
    }

    private fun awaitItems(count: Int) {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            if (viewModel.state.value.items.size == count && !viewModel.state.value.isLoading) return
            Thread.sleep(20)
        }
    }
}
