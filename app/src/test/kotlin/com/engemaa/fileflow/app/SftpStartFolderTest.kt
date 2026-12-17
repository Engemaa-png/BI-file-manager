package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import com.engemaa.fileflow.feature.browser.ArchiveBridge
import com.engemaa.fileflow.feature.browser.BrowserViewModel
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
import com.engemaa.fileflow.feature.browser.StartNotice

/**
 * The folder a saved server opens on.
 *
 * He can save a server with the folder it should start in. It is a starting point, never a
 * trap: a folder that has gone opens the top folder and says so.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SftpStartFolderTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val noArchive = object : ArchiveBridge {
        override fun sink(destinationFolderId: String) = error("not used here")

        override suspend fun sources(files: List<com.engemaa.fileflow.core.model.StorageFile>) =
            emptyList<com.engemaa.fileflow.core.archive.ZipSource>()
    }

    private fun browser(startFolder: String?): BrowserViewModel {
        val provider = FileSystemStorageProvider(context, "test.files")
        return BrowserViewModel(
            provider = provider,
            engine = FileOperationEngine(provider),
            archiveBridge = noArchive,
            rootFolderId = root.absolutePath,
            rootFolderName = "Internal storage",
            startFolderId = startFolder,
        )
    }

    private lateinit var root: File
    private lateinit var sub: File

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        root = folder.newFolder("server")
        sub = File(root, "home/files").apply { mkdirs() }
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
    fun `the saved folder is what opens`() = runTest {
        val model = browser(sub.absolutePath)
        awaitCondition("the saved folder is open") { model.state.value.folderId == sub.absolutePath }
        assertEquals(
            listOf("Internal storage", "home", "files"),
            model.state.value.crumbs.map { it.name },
        )
    }

    @Test
    fun `a saved folder that has gone opens the top one and says why`() = runTest {
        val model = browser(File(root, "no-such-folder").absolutePath)
        awaitCondition("the top folder is open") { model.state.value.folderId == root.absolutePath }
        // The reason is a fact the screen words, not an English sentence built here.
        assertEquals(
            com.engemaa.fileflow.feature.browser.StartNotice.FOLDER_MISSING,
            model.state.value.startNotice,
        )
    }

    @Test
    fun `no saved folder opens the top one and says nothing`() = runTest {
        val model = browser(null)
        awaitCondition("the top folder is open") { model.state.value.folderId == root.absolutePath }
        assertTrue(model.state.value.message.isNullOrEmpty())
        assertEquals(null, model.state.value.startNotice)
    }

    @Test
    fun `the folder is kept with the server`() {
        val store = SftpConnectionStore(context)
        val saved = SftpConnection(
            id = "one",
            name = "Home server",
            host = "example.test",
            user = "ahmed",
            startPath = "/home/ahmed/files",
        )
        store.save(saved)
        assertEquals("/home/ahmed/files", store.find("one")?.startPath)
        store.delete("one")
        assertEquals(null, store.find("one"))
    }
}
