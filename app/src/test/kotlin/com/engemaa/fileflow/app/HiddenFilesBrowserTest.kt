package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import com.engemaa.fileflow.feature.browser.ArchiveBridge
import com.engemaa.fileflow.feature.browser.BrowserViewModel
import com.engemaa.fileflow.feature.browser.HiddenFilesRepository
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
import com.engemaa.fileflow.core.archive.ZipSource
import com.engemaa.fileflow.core.model.StorageFile

/** Showing and hiding the dot files, from the switch he actually flips. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HiddenFilesBrowserTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var root: File
    private var shown = false
    private lateinit var viewModel: BrowserViewModel

    private val noArchive = object : ArchiveBridge {
        override fun sink(destinationFolderId: String) = error("not used here")

        override suspend fun sources(files: List<com.engemaa.fileflow.core.model.StorageFile>) =
            emptyList<com.engemaa.fileflow.core.archive.ZipSource>()
    }

    private val store = object : HiddenFilesRepository {
        override fun showHidden(): Boolean = shown
        override fun save(showHidden: Boolean) {
            shown = showHidden
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        root = folder.newFolder("internal")
        File(root, ".nomedia").writeText("")
        File(root, "note.txt").writeText("hello")
        val provider = FileSystemStorageProvider(context, "test.files")
        viewModel = BrowserViewModel(
            provider = provider,
            engine = FileOperationEngine(provider),
            archiveBridge = noArchive,
            hiddenFilesRepository = store,
            rootFolderId = root.absolutePath,
            rootFolderName = "Internal storage",
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun awaitCondition(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError(what)
    }

    @Test
    fun `a dot file is not on screen until he asks for it`() = runTest {
        awaitCondition("the folder is read") { viewModel.state.value.items.isNotEmpty() }
        val names = viewModel.state.value.items.map { it.name }
        assertTrue("the ordinary file is there", names.contains("note.txt"))
        assertFalse("the dot file is not", names.contains(".nomedia"))

        viewModel.setShowHidden(true)
        awaitCondition("the dot file is on screen") {
            viewModel.state.value.items.any { it.name == ".nomedia" }
        }
        assertTrue("the choice is kept", shown)

        viewModel.setShowHidden(false)
        awaitCondition("the dot file is gone again") {
            viewModel.state.value.items.none { it.name == ".nomedia" }
        }
        assertEquals(listOf("note.txt"), viewModel.state.value.items.map { it.name })
    }
}
