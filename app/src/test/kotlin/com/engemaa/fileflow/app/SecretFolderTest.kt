package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.app.data.SecretStore
import com.engemaa.fileflow.app.services.ProviderSecretBridge
import com.engemaa.fileflow.core.archive.ZipSink
import com.engemaa.fileflow.core.archive.ZipSource
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.secret.SecretGesture
import com.engemaa.fileflow.core.secret.SecretKeeper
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
 * The secret folder, end to end.
 *
 * He asked for a folder whose contents live in the app's own storage, opened by a passphrase,
 * and which can be taken back out to real storage. The two things it must never do: leave the
 * files at their old path, and let the folder out without the phrase.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecretFolderTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var viewModel: BrowserViewModel
    private lateinit var bridge: ProviderSecretBridge
    private lateinit var root: File
    private lateinit var secret: File

    private val noArchive = object : ArchiveBridge {
        override fun sink(destinationFolderId: String): ZipSink = error("not used here")
        override suspend fun sources(files: List<StorageFile>): List<ZipSource> = emptyList()
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        root = folder.newFolder("internal")
        secret = File(root, "Private").apply { mkdirs() }
        File(secret, "a.txt").writeText("one")
        File(secret, "inner").mkdirs()
        File(secret, "inner/b.txt").writeText("two")
        // The app's storage lives as long as the test process does, so anything an earlier
        // test hid is dropped before this one starts.
        val leftovers = SecretStore(context)
        val cleaner = SecretKeeper(index = leftovers, payloads = leftovers)
        cleaner.folders().forEach { folder -> cleaner.forget(folder.id) }
        val provider = FileSystemStorageProvider(context, "test.files")
        bridge = ProviderSecretBridge(context = context, provider = provider)
        viewModel = BrowserViewModel(
            provider = provider,
            engine = FileOperationEngine(provider),
            archiveBridge = noArchive,
            secretBridge = bridge,
            rootFolderId = root.absolutePath,
            rootFolderName = "Internal storage",
        )
        viewModel.openFolderById(secret.absolutePath, "Private")
        awaitCondition("the folder is read") { viewModel.state.value.items.size == 2 }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `hiding moves the files into the app and empties the path`() = runTest {
        hide()

        awaitCondition("the folder is gone from the phone") { !secret.exists() }
        val hidden = bridge.folders().single()
        assertEquals("Private", hidden.originalName)
        assertEquals(2, hidden.files)
        assertEquals(2, bridge.contents(hidden.id).size)
    }

    @Test
    fun `only the passphrase opens it`() = runTest {
        hide()
        val hidden = bridge.folders().single()

        assertTrue(viewModel.openSecret(hidden.id, "open sesame"))
        assertFalse(viewModel.openSecret(hidden.id, "open sesamf"))
    }

    @Test
    fun `revealing writes everything back where it came from`() = runTest {
        hide()
        val hidden = bridge.folders().single()

        assertEquals(
            "both files are inside the app with their bytes: " + bridge.contents(hidden.id),
            listOf(3L, 3L),
            bridge.contents(hidden.id).map { it.size }.sorted(),
        )

        viewModel.revealSecret(hidden.id)

        // Both files, not the first one: revealing writes them one at a time, so waiting
        // for a.txt alone lets the test read the second before it is back and fail as if
        // the work had lost it.
        awaitCondition("the files are back") {
            File(secret, "a.txt").exists() && File(secret, "inner/b.txt").exists()
        }
        assertEquals("one", File(secret, "a.txt").readText())
        assertEquals("two", File(secret, "inner/b.txt").readText())
        awaitCondition("nothing is hidden any more") { bridge.folders().isEmpty() }
    }

    private fun hide() {
        viewModel.hideCurrentFolderAsSecret(
            name = "Private",
            passphrase = "open sesame",
            gesture = SecretGesture.DOUBLE_TAP,
            tapFileName = "a.txt",
        )
        // Hiding runs on the app's own job, so the test waits for it to land rather than
        // reading the list before anything is in it.
        awaitCondition("the folder is hidden") { bridge.folders().isNotEmpty() }
    }

    private fun awaitCondition(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError(
            what + ". Hidden: " + bridge.folders().map { it.name + " " + it.files } +
                "; message: " + viewModel.state.value.message +
                "; on disk: " + secret.list()?.joinToString().orEmpty(),
        )
    }
}
