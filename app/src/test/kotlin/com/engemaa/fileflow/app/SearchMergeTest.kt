package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.index.IndexEntry
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexQuery
import com.engemaa.fileflow.core.index.IndexState
import com.engemaa.fileflow.core.model.SearchNote
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import com.engemaa.fileflow.feature.browser.BrowserViewModel
import com.engemaa.fileflow.feature.browser.ports.ArchiveBridge
import com.engemaa.fileflow.feature.browser.ports.IndexBridge
import com.engemaa.fileflow.core.archive.ZipSink
import com.engemaa.fileflow.core.archive.ZipSource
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
 * A smart search asks the indexes, then the folders.
 *
 * Reported from the phone: a search found only what the index held, so a file he could
 * see in the folder never came back because the index had been built before it existed.
 * The index's results now come first and the folders are walked for the rest.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SearchMergeTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var viewModel: BrowserViewModel
    private lateinit var root: File
    private lateinit var provider: FileSystemStorageProvider

    private val noArchive = object : ArchiveBridge {
        override fun sink(destinationFolderId: String): ZipSink = error("not used here")
        override suspend fun sources(files: List<StorageFile>): List<ZipSource> = emptyList()
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        root = folder.newFolder("internal")
        // One file the index knows about, and one made after the index was built.
        File(root, "indexed.txt").writeText("old")
        File(root, "fresh.txt").writeText("new")
        provider = FileSystemStorageProvider(context, "test.files")
        val indexed = File(root, "indexed.txt")
        val index = object : IndexBridge {
            override fun groups(): List<IndexGroup> = listOf(
                IndexGroup(
                    id = "everything",
                    name = "Everything",
                    state = IndexState(builtAt = 1_000L, entries = 1),
                ),
            )

            override fun search(
                groupIds: List<String>,
                query: IndexQuery,
                limit: Int,
            ): List<IndexEntry> = listOf(
                IndexEntry(
                    fileId = indexed.absolutePath,
                    providerId = provider.providerId,
                    name = "indexed.txt",
                    folderId = root.absolutePath,
                    path = indexed.absolutePath,
                    isDirectory = false,
                    sizeBytes = 3L,
                    modifiedAt = 0L,
                ),
            )

            override fun forget(providerId: String, fileId: String) = Unit
        }
        viewModel = BrowserViewModel(
            provider = provider,
            engine = FileOperationEngine(provider),
            archiveBridge = noArchive,
            indexBridge = index,
            rootFolderId = root.absolutePath,
            rootFolderName = "Internal storage",
        )
        viewModel.openFolderById(root.absolutePath, "Internal storage")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a smart search gives the index's results first and the folder's after`() = runTest {
        viewModel.updateSearchQuery("txt")

        awaitCondition(testScheduler, "both files come back") {
            viewModel.state.value.searchOutcome?.hits?.size == 2
        }
        val hits = viewModel.state.value.searchOutcome?.hits.orEmpty().map { it.file.name }
        assertEquals("the index first, then the folder: " + hits, listOf("indexed.txt", "fresh.txt"), hits)
        assertTrue(
            "the line says where the results came from: " + viewModel.state.value.searchNote,
            viewModel.state.value.searchNote is SearchNote.IndexThenFolders,
        )
    }

    private fun awaitCondition(
        scheduler: kotlinx.coroutines.test.TestCoroutineScheduler,
        what: String,
        condition: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            // The search waits a moment before it runs, so the test moves that clock forward
            // rather than sleeping on it: sleeping holds the one test thread and the wait
            // would never end.
            scheduler.advanceUntilIdle()
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError(
            what + ". Hits: " + viewModel.state.value.searchOutcome?.hits?.map { it.file.name } +
                "; searching: " + viewModel.state.value.searching +
                "; note: " + viewModel.state.value.searchNote +
                "; message: " + viewModel.state.value.message,
        )
    }
}
