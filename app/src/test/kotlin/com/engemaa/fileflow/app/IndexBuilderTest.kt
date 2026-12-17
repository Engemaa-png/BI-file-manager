package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.index.IndexFolder
import com.engemaa.fileflow.core.index.IndexScope
import com.engemaa.fileflow.core.index.IndexScopeKind
import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InputStream
import java.io.OutputStream
import com.engemaa.fileflow.app.services.IndexBuildLimits
import com.engemaa.fileflow.app.services.IndexBuilder

/**
 * The walk that builds the index, against a fake storage.
 *
 * These are the promises that matter to a person using search: the index covers
 * what they chose and nothing else, a folder it cannot read does not cost them
 * the rest, and a build that had to stop says so instead of pretending it
 * covered everything.
 */
class IndexBuilderTest {

    private fun file(
        id: String,
        name: String,
        parentId: String,
        isDirectory: Boolean = false,
        size: Long = 10L,
    ) = StorageFile(
        id = id,
        name = name,
        parentId = parentId,
        isDirectory = isDirectory,
        size = size,
        modifiedAt = 1_700_000_000_000L,
        mimeType = null,
        providerId = FAKE_PROVIDER,
    )

    @Test
    fun writesDownEveryEntryWithItsPath() = runTest {
        val provider = FakeProvider(
            children = mapOf(
                "root" to listOf(
                    file("a", "alpha.txt", "root"),
                    file("docs", "Docs", "root", isDirectory = true),
                ),
                "docs" to listOf(file("b", "beta.pdf", "docs")),
            ),
        )

        val result = IndexBuilder(provider).build("root", "", IndexScope())

        assertEquals(listOf("alpha.txt", "Docs", "Docs/beta.pdf"), result.entries.map { it.path })
        assertEquals("docs", result.entries.first { it.name == "beta.pdf" }.folderId)
        assertEquals("pdf", result.entries.first { it.name == "beta.pdf" }.extension)
        assertFalse(result.stoppedEarly)
        assertEquals(0, result.foldersSkipped)
    }

    @Test
    fun aFolderScopeKeepsOnlyThatFolderAndWhatIsInsideIt() = runTest {
        val provider = FakeProvider(
            children = mapOf(
                "root" to listOf(
                    file("keep", "Keep", "root", isDirectory = true),
                    file("other", "Other", "root", isDirectory = true),
                    file("loose", "loose.txt", "root"),
                ),
                "keep" to listOf(file("k1", "in.txt", "keep")),
                "other" to listOf(file("o1", "out.txt", "other")),
            ),
        )

        val scope = IndexScope(
            kind = IndexScopeKind.FOLDER,
            folders = listOf(IndexFolder(id = "keep", path = "Keep")),
        )
        val result = IndexBuilder(provider).build("root", "", scope)

        assertEquals(listOf("Keep/in.txt"), result.entries.map { it.path })
    }

    @Test
    fun aGroupOverTwoFoldersWalksBothAndNothingElse() = runTest {
        val provider = FakeProvider(
            children = mapOf(
                "root" to listOf(
                    file("one", "One", "root", isDirectory = true),
                    file("two", "Two", "root", isDirectory = true),
                    file("three", "Three", "root", isDirectory = true),
                ),
                "one" to listOf(file("a", "a.txt", "one")),
                "two" to listOf(file("b", "b.txt", "two")),
                "three" to listOf(file("c", "c.txt", "three")),
            ),
        )
        val scope = IndexScope(
            kind = IndexScopeKind.FOLDER,
            folders = listOf(IndexFolder("one", "One"), IndexFolder("two", "Two")),
        )

        val result = IndexBuilder(provider).build("root", "", scope)

        assertEquals(listOf("One/a.txt", "Two/b.txt"), result.entries.map { it.path })
    }

    @Test
    fun anExtensionsScopeKeepsOnlyThoseFiles() = runTest {
        val provider = FakeProvider(
            children = mapOf(
                "root" to listOf(
                    file("a", "notes.txt", "root"),
                    file("b", "photo.jpg", "root"),
                    file("dir", "Photos", "root", isDirectory = true),
                ),
                "dir" to listOf(file("c", "deeper.txt", "dir")),
            ),
        )

        val scope = IndexScope(kind = IndexScopeKind.EXTENSIONS, extensions = setOf("txt"))
        val result = IndexBuilder(provider).build("root", "", scope)

        assertEquals(listOf("notes.txt", "Photos/deeper.txt"), result.entries.map { it.path })
    }

    @Test
    fun aFolderItCannotReadIsCountedAndTheRestIsStillIndexed() = runTest {
        val provider = FakeProvider(
            children = mapOf(
                "root" to listOf(
                    file("locked", "Locked", "root", isDirectory = true),
                    file("open", "Open", "root", isDirectory = true),
                ),
                "open" to listOf(file("x", "fine.txt", "open")),
            ),
            refused = setOf("locked"),
        )

        val result = IndexBuilder(provider).build("root", "", IndexScope())

        assertEquals(1, result.foldersSkipped)
        assertTrue(result.entries.any { it.name == "fine.txt" })
        assertFalse(result.stoppedEarly)
    }

    @Test
    fun aBuildThatHitsItsLimitSaysItStoppedEarly() = runTest {
        val provider = FakeProvider(
            children = mapOf(
                "root" to (1..20).map { file("f$it", "file$it.txt", "root") },
            ),
        )

        val result = IndexBuilder(provider, IndexBuildLimits(maxEntries = 5)).build(
            "root",
            "",
            IndexScope(),
        )

        assertEquals(5, result.entries.size)
        assertTrue(result.stoppedEarly)
    }

    @Test
    fun aTreeDeeperThanTheLimitIsCutAndReported() = runTest {
        val provider = FakeProvider(
            children = mapOf(
                "root" to listOf(file("d1", "one", "root", isDirectory = true)),
                "d1" to listOf(file("d2", "two", "d1", isDirectory = true)),
                "d2" to listOf(file("d3", "three", "d2", isDirectory = true)),
                "d3" to listOf(file("leaf", "deep.txt", "d3")),
            ),
        )

        val result = IndexBuilder(provider, IndexBuildLimits(maxDepth = 1)).build(
            "root",
            "",
            IndexScope(),
        )

        assertTrue(result.stoppedEarly)
        assertFalse(result.entries.any { it.name == "deep.txt" })
    }

    @Test
    fun aLargeTreeIsBuiltAndSaysHowLongItTook() = runTest {
        // Twenty thousand entries across a thousand folders, which is a full phone
        // rather than a tidy one. The bound is a floor, not a benchmark: it catches
        // an accidental cost that turns seconds into minutes.
        val children = mutableMapOf<String, List<StorageFile>>()
        children["root"] = (0 until 1_000).map { index ->
            file("folder-$index", "folder-$index", "root", isDirectory = true)
        }
        (0 until 1_000).forEach { index ->
            children["folder-$index"] = (0 until 20).map { fileIndex ->
                file("f-$index-$fileIndex", "file-$fileIndex.txt", "folder-$index")
            }
        }
        val provider = FakeProvider(children = children)

        val started = System.nanoTime()
        val result = IndexBuilder(provider).build("root", "", IndexScope())
        val millis = (System.nanoTime() - started) / 1_000_000
        println("[perf] index build of 21,000 entries took " + millis + " ms")

        assertEquals(21_000, result.entries.size)
        assertTrue("a 21,000 entry build took " + millis + " ms", millis < 5_000)
    }

    private class FakeProvider(
        private val children: Map<String, List<StorageFile>>,
        private val refused: Set<String> = emptySet(),
    ) : StorageProvider {

        override val providerId: String = FAKE_PROVIDER

        override suspend fun capabilities(fileId: String?): ProviderCapabilities =
            ProviderCapabilities()

        override suspend fun list(parentId: String): List<StorageFile> {
            if (parentId in refused) {
                throw StorageException(StorageErrorKind.PERMISSION_DENIED, "refused")
            }
            return children[parentId].orEmpty()
        }

        override suspend fun get(fileId: String): StorageFile? =
            children.values.flatten().firstOrNull { it.id == fileId }

        override suspend fun createDirectory(parentId: String, name: String): StorageFile =
            error("not needed")

        override suspend fun rename(fileId: String, newName: String): StorageFile =
            error("not needed")

        override suspend fun delete(fileId: String) = error("not needed")

        override suspend fun openRead(fileId: String): InputStream = error("not needed")

        override suspend fun openWrite(
            parentId: String,
            name: String,
            mimeType: String?,
        ): OutputStream = error("not needed")
    }

    private companion object {
        const val FAKE_PROVIDER = "fake"
    }
}
