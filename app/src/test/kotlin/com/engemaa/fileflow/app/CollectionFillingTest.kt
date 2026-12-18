package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.app.data.CollectionStore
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Getting files into a collection.
 *
 * He reported two ways that were missing: making a collection while files are selected,
 * without cancelling the selection first, and putting files into a collection without
 * walking to their folder first.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CollectionFillingTest {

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
        File(root, "one.txt").writeText("1")
        File(root, "two.txt").writeText("2")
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
        viewModel.openFolderById(root.absolutePath, "Internal storage")
        awaitCondition("the folder is read") { viewModel.state.value.items.size == 2 }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a collection is made with the selection in it, without cancelling first`() = runTest {
        viewModel.state.value.items.forEach { viewModel.toggleSelection(it) }
        assertEquals(2, viewModel.state.value.picked.size)

        viewModel.createCollectionAndAdd("Review team")

        val collection = store.all().single()
        assertEquals("Review team", collection.name)
        // The order the picks come back in is the map's, not his: what matters is both.
        assertEquals(
            "both picked files are in it: " + collection.entries.map { it.name },
            listOf("one.txt", "two.txt"),
            collection.entries.map { it.name }.sorted(),
        )
        assertTrue("the selection is done with", viewModel.state.value.picked.isEmpty())
    }

    @Test
    fun `files go into a collection through the picker`() = runTest {
        viewModel.createCollection("Picker")
        val collection = store.all().single()

        viewModel.startAddFilesToCollection(collection.id)
        awaitCondition("the picker lists the folder") {
            viewModel.state.value.addFilesPicker?.items?.size == 2
        }
        val picker = viewModel.state.value.addFilesPicker!!
        picker.items.forEach { viewModel.pickerToggle(it) }
        viewModel.pickerAdd()

        assertEquals(
            "both files are in the collection: " + store.all().single().entries.map { it.name },
            listOf("one.txt", "two.txt"),
            store.all().single().entries.map { it.name }.sorted(),
        )
        assertEquals("the picker is closed", null, viewModel.state.value.addFilesPicker)
    }

    private fun awaitCondition(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError(
            what + ". Items: " + viewModel.state.value.items.map { it.name } +
                "; picker: " + viewModel.state.value.addFilesPicker?.items?.map { it.name } +
                "; message: " + viewModel.state.value.message,
        )
    }
}
