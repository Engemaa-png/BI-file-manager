package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import com.engemaa.fileflow.feature.browser.BrowserViewModel
import com.engemaa.fileflow.feature.browser.ArchiveBridge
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
import com.engemaa.fileflow.core.archive.ZipSource
import com.engemaa.fileflow.core.model.StorageFile

/**
 * Keeping more than one folder open.
 *
 * A tab has to restore the folder he left and the trail above it, the strip has to follow
 * wherever he goes, and the last tab has to stay: a browser with no tab has nothing to show.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TabsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var viewModel: BrowserViewModel
    private lateinit var root: File
    private lateinit var one: File
    private lateinit var two: File

    private val noArchive = object : ArchiveBridge {
        override fun sink(destinationFolderId: String) =
            error("not used here")

        override suspend fun sources(files: List<com.engemaa.fileflow.core.model.StorageFile>) =
            emptyList<com.engemaa.fileflow.core.archive.ZipSource>()
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        root = folder.newFolder("internal")
        one = File(root, "One").apply { mkdirs() }
        two = File(root, "Two").apply { mkdirs() }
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

    /** The loads run on the IO dispatcher, so the test waits for the list, not for a clock. */
    private fun awaitCondition(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError(what)
    }

    @Test
    fun `opening a tab keeps the folder he is in, and switching goes back to it`() = runTest {
        viewModel.openFolderById(one.absolutePath, "One")
        awaitCondition("One is open") { viewModel.state.value.folderId == one.absolutePath }

        viewModel.openTab()
        assertEquals("a second tab is open", 2, viewModel.state.value.tabs.size)

        // In the second tab he goes somewhere else; the first one must not follow.
        viewModel.openFolderById(two.absolutePath, "Two")
        awaitCondition("Two is open") { viewModel.state.value.folderId == two.absolutePath }
        assertEquals(two.absolutePath, viewModel.state.value.tabs.last().folderId)

        val first = viewModel.state.value.tabs.first()
        viewModel.switchTab(first.id)
        awaitCondition("back in One") { viewModel.state.value.folderId == one.absolutePath }
        assertEquals("One", viewModel.state.value.crumbs.last().name)
    }

    @Test
    fun `the strip follows where he goes, so it cannot show another folder`() = runTest {
        viewModel.openFolderById(one.absolutePath, "One")
        awaitCondition("One is open") { viewModel.state.value.folderId == one.absolutePath }
        viewModel.openTab()
        viewModel.openFolderById(two.absolutePath, "Two")
        awaitCondition("Two is open") { viewModel.state.value.folderId == two.absolutePath }

        val active = viewModel.state.value.tabs.first { it.id == viewModel.state.value.activeTabId }
        assertEquals(two.absolutePath, active.folderId)
        assertEquals("Two", active.title)
    }

    @Test
    fun `closing a tab moves to its neighbour, and the last one stays`() = runTest {
        viewModel.openFolderById(one.absolutePath, "One")
        awaitCondition("One is open") { viewModel.state.value.folderId == one.absolutePath }
        viewModel.openTab()
        viewModel.openFolderById(two.absolutePath, "Two")
        awaitCondition("Two is open") { viewModel.state.value.folderId == two.absolutePath }
        val tabs = viewModel.state.value.tabs
        assertEquals(2, tabs.size)

        viewModel.closeTab(tabs.last().id)
        awaitCondition("one tab left") { viewModel.state.value.tabs.size == 1 }
        assertTrue(viewModel.state.value.folderId != null)

        viewModel.closeTab(viewModel.state.value.tabs.single().id)
        assertEquals("the last tab is not closed", 1, viewModel.state.value.tabs.size)
    }
}
