package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import com.engemaa.fileflow.feature.browser.ports.ArchiveBridge
import com.engemaa.fileflow.feature.browser.BrowserViewModel
import com.engemaa.fileflow.core.archive.ZipSink
import com.engemaa.fileflow.core.archive.ZipSource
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

/**
 * Creating a file inside a collection.
 *
 * Reported from the phone: the option was there and nothing was ever created. The cause
 * was that a collection place has no folder of its own, so the create call returned at
 * once; the file is now created in the collection's own folder and shows in the
 * collection, and a collection without one says so instead of doing nothing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CollectionCreateTest {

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
        // The store keeps its collections in the app's preferences, which live as long as
        // the test process does: without this a collection left by another test makes
        // "the only collection" untrue, and the failure would be in the test, not the code.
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
    fun `a file created inside a collection is on disk and in the collection`() = runTest {
        viewModel.createCollection("Holiday photos")
        val collection = store.all().single()
        viewModel.setCollectionDestination(collection.id, root.absolutePath, "Internal")
        viewModel.viewCollection(collection.id)

        viewModel.createFile("note.txt")
        awaitFile(File(root, "note.txt"))

        assertTrue(
            "the file is on disk. In the folder: " +
                root.list()?.joinToString().orEmpty() +
                "; collections: " + store.all().map { it.name + " " + it.entries.size } +
                "; message: " + viewModel.state.value.message,
            File(root, "note.txt").exists(),
        )
        // The entry is written after the file exists, so reading the collection here was
        // reading it too early on a slower machine - the same fault as the folder test below.
        awaitCondition(
            "the file is in the collection. Collections: " +
                store.all().map { it.name + " " + it.entries.size } +
                "; message: " + viewModel.state.value.message,
        ) {
            store.all().single().entries.any { it.name == "note.txt" }
        }
        assertEquals(listOf("note.txt"), store.all().single().entries.map { it.name })
        // The collection place is reloaded after the create, and that reload is another
        // trip to the disk: waiting for the file alone made this pass here and fail on a
        // slower machine, which is a fault in the test rather than in the app.
        awaitCondition(
            "the file shows in the collection place. Items: " +
                viewModel.state.value.items.map { it.name } +
                "; message: " + viewModel.state.value.message +
                "; on disk: " + root.list()?.joinToString(),
        ) {
            viewModel.state.value.items.any { it.name == "note.txt" }
        }
    }

    @Test
    fun `a folder created inside a collection is on disk and in the collection`() = runTest {
        viewModel.createCollection("Work")
        val collection = store.all().single()
        viewModel.setCollectionDestination(collection.id, root.absolutePath, "Internal")
        viewModel.viewCollection(collection.id)

        viewModel.createFolder("Receipts")
        awaitFile(File(root, "Receipts"))

        assertTrue(
            "the folder is on disk. In the folder: " +
                root.list()?.joinToString().orEmpty() +
                "; message: " + viewModel.state.value.message,
            File(root, "Receipts").isDirectory,
        )
        // The entry is written after the folder exists, so waiting for the disk alone reads
        // the collection a moment too early on a slow machine. Wait for the entry itself.
        awaitCondition(
            "the folder shows in the collection. Entries: " +
                store.all().single().entries.map { it.name } +
                "; message: " + viewModel.state.value.message,
        ) {
            store.all().single().entries.any { it.name == "Receipts" }
        }
        assertEquals(listOf("Receipts"), store.all().single().entries.map { it.name })
    }

    @Test
    fun `a collection made with a folder keeps it, across a restart`() = runTest {
        viewModel.createCollection("With a folder", root.absolutePath, "Internal")

        val saved = CollectionStore(context).all().single()
        assertEquals(root.absolutePath, saved.destinationFolderId)
        assertEquals("Internal", saved.destinationFolderName)
    }

    @Test
    fun `a collection's folder can be changed afterwards`() = runTest {
        viewModel.createCollection("Later")
        val id = store.all().single().id

        viewModel.setCollectionDestination(id, root.absolutePath, "Internal")

        val saved = CollectionStore(context).all().single()
        assertEquals(root.absolutePath, saved.destinationFolderId)
        assertEquals("Internal", saved.destinationFolderName)
    }

    @Test
    fun `a collection with no folder refuses before it asks for a name`() = runTest {
        viewModel.createCollection("Nowhere")
        viewModel.viewCollection(store.all().single().id)

        // The screen asks this before it opens the name question, so he is told rather than
        // typing a name and then being refused.
        assertFalse(
            "a collection with no folder cannot create: " + viewModel.state.value.message,
            viewModel.state.value.canCreateHere,
        )

        viewModel.setCollectionDestination(store.all().single().id, root.absolutePath, "Internal")
        assertTrue(
            "with a folder it can: " + viewModel.state.value.message,
            viewModel.state.value.canCreateHere,
        )
    }

    @Test
    fun `a collection with no folder says so instead of doing nothing`() = runTest {
        viewModel.createCollection("Nowhere")
        viewModel.viewCollection(store.all().single().id)

        viewModel.createFile("note.txt")

        val message = viewModel.state.value.message
        assertTrue(
            "the message explains what to do: " + message,
            message?.saysLine(
                com.engemaa.fileflow.feature.browser.R.string.msg_collection_no_folder,
            ) == true,
        )
        assertEquals(0, root.listFiles()?.size ?: 0)
    }

    /** Waits for something the app does on another dispatcher, and says what it waited for. */
    private fun awaitCondition(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError(what)
    }

    /** The create runs on the IO dispatcher, so the test waits for the disk, not for a clock. */
    private fun awaitFile(target: File) {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            if (target.exists()) return
            Thread.sleep(20)
        }
    }
}
