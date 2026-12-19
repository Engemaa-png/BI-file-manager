package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.app.data.SearchIndexStore
import com.engemaa.fileflow.app.services.IndexBuildProgress
import com.engemaa.fileflow.app.services.IndexBuildRunner
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexQuery
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A build that runs without a screen holding it open.
 *
 * He reported having to sit on the screen until an index finished. The build now runs on
 * the app's own job: this starts one and never waits on it, the way the app does, and the
 * rows still land in the index and the progress line says when it is done.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IndexBuildRunnerTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var store: SearchIndexStore
    private lateinit var runner: IndexBuildRunner
    private lateinit var root: File

    @Before
    fun setUp() {
        root = folder.newFolder("internal")
        File(root, "one.txt").writeText("1")
        File(root, "two.txt").writeText("2")
        val inner = File(root, "Inner")
        inner.mkdirs()
        File(inner, "three.txt").writeText("3")
        store = SearchIndexStore(context)
        store.groups().forEach { store.deleteGroup(it.id) }
        val provider = FileSystemStorageProvider(context, "test.files")
        runner = IndexBuildRunner(
            store = store,
            provider = provider,
            rootFolderId = root.absolutePath,
            rootFolderName = "Internal storage",
        )
    }

    @Test
    fun `a build started here finishes without anyone waiting on it`() {
        val group = IndexGroup(id = "everything", name = "Everything")
        store.saveGroup(group)

        assertTrue("the build starts", runner.start(group))

        val finished = awaitFinished()
        assertFalse("it says it is done", finished.running)
        assertFalse("it did not fail", finished.failed)
        // Two files and a folder at the top, and one file inside the folder: the walk writes
        // the folders down as well as the files.
        assertEquals(4, finished.scanned)
        assertNotNull("the result is kept for the line", runner.lastResult)
        // The group records what it holds, and a search for a name in it finds that file: an
        // empty query is not a search, so the count is asked of the group itself.
        assertEquals(4, store.group(group.id)?.state?.entries)
        assertEquals(
            listOf("one.txt"),
            store.search(listOf(group.id), IndexQuery(text = "one"), limit = 50).map { it.name },
        )
    }

    @Test
    fun `a second build waits its turn instead of being refused`() {
        val first = IndexGroup(id = "one", name = "One")
        val second = IndexGroup(id = "two", name = "Two")
        store.saveGroup(first)
        store.saveGroup(second)

        // Asking for two in a row is a queue now, not a refusal: he reported that starting
        // one index blocked the rest, so the second was never built at all.
        assertTrue("the first is accepted", runner.start(first))
        assertTrue("the second is accepted", runner.start(second))

        // Both are built, one after the other, and the last one to land is the second.
        val deadline = System.currentTimeMillis() + 10_000
        var built = store.groups().filter { it.state.exists }.map { it.name }
        while (System.currentTimeMillis() < deadline && built.size < 2) {
            Thread.sleep(20)
            built = store.groups().filter { it.state.exists }.map { it.name }
        }
        assertTrue("both groups were built: " + built, built.containsAll(listOf("One", "Two")))
    }

    private fun awaitFinished(): IndexBuildProgress {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            val progress = runner.progress.value
            if (progress != null && !progress.running) return progress
            Thread.sleep(20)
        }
        throw AssertionError(
            "the build never finished. Progress: " + runner.progress.value +
                "; groups: " + store.groups().map { it.name + " " + it.state.entries },
        )
    }
}
