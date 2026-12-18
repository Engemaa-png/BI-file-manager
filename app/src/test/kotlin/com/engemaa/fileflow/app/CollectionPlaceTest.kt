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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Going back to a collection after opening a folder inside it.
 *
 * Reported from the phone: open a folder a collection holds, then go back to the
 * collection's first folder, and the app says the path is wrong and will not open it. The
 * collection's crumb was handed to the folder provider as if it were a folder. Now a folder
 * opens under the collection and the collection's crumb goes back to the collection's own
 * list.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CollectionPlaceTest {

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

    /** A collection holding one folder, open on the screen. */
    private fun openCollectionHoldingAFolder() {
        viewModel.createCollection("Photos")
        val collection = store.all().single()
        viewModel.setCollectionDestination(collection.id, root.absolutePath, "Internal")
        viewModel.viewCollection(collection.id)
        viewModel.createFolder("Trips")
        awaitCondition("the folder is on disk") { File(root, "Trips").isDirectory }
        awaitCondition("the folder shows in the collection") {
            viewModel.state.value.items.any { it.name == "Trips" }
        }
    }

    @Test
    fun `a folder opens under the collection and its crumb goes back to the collection`() = runTest {
        openCollectionHoldingAFolder()
        val trips = viewModel.state.value.items.first { it.name == "Trips" }

        viewModel.openFolder(trips)
        awaitCondition("the folder is open") { viewModel.state.value.currentName == "Trips" }
        assertEquals(2, viewModel.state.value.crumbs.size)

        viewModel.openCrumb(viewModel.state.value.crumbs.first())
        // The collection's list is read again when its crumb is tapped, so the rows arrive a
        // moment after the crumbs do: waiting for the crumbs alone read the list too early.
        awaitCondition("the collection lists its folder again") {
            viewModel.state.value.currentName == "Photos" &&
                viewModel.state.value.crumbs.size == 1 &&
                viewModel.state.value.items.any { it.name == "Trips" }
        }
        assertNull(viewModel.state.value.errorMessage)
    }

    @Test
    fun `the back arrow from a folder inside a collection goes back to the collection`() = runTest {
        openCollectionHoldingAFolder()
        viewModel.openFolder(viewModel.state.value.items.first { it.name == "Trips" })
        awaitCondition("the folder is open") { viewModel.state.value.currentName == "Trips" }

        assertTrue(viewModel.navigateUp())
        awaitCondition("the collection is back") { viewModel.state.value.currentName == "Photos" }
        assertNull(viewModel.state.value.errorMessage)
        assertEquals(1, viewModel.state.value.crumbs.size)
    }

    @Test
    fun `leaving the collection from a folder inside it goes back to where it was opened`() = runTest {
        openCollectionHoldingAFolder()
        viewModel.openFolder(viewModel.state.value.items.first { it.name == "Trips" })
        awaitCondition("the folder is open") { viewModel.state.value.currentName == "Trips" }
        assertTrue(viewModel.state.value.inCollectionPlace)

        viewModel.leaveCollectionPlace()

        // Where the collection was opened from, not the folder inside it: opening a folder
        // used to forget that, which left the exit pointing at the folder he was standing in.
        awaitCondition("the folder the collection was opened from is back") {
            viewModel.state.value.currentName == "Internal storage" &&
                viewModel.state.value.collectionPlaceId == null
        }
        assertNull(viewModel.state.value.errorMessage)
    }

    /** Waits for something the app does on another dispatcher, and says what it waited for. */
    private fun awaitCondition(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError(
            what + ". Crumbs: " + viewModel.state.value.crumbs.map { it.name } +
                "; items: " + viewModel.state.value.items.map { it.name } +
                "; message: " + viewModel.state.value.message +
                "; error: " + viewModel.state.value.errorMessage,
        )
    }
}
