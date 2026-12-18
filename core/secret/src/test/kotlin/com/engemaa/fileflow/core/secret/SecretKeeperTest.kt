package com.engemaa.fileflow.core.secret

import java.io.ByteArrayInputStream
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hiding a folder, opening it, and taking it back out.
 *
 * What the feature promises: the files are in the app's own storage, the passphrase is the
 * only way in, and revealing writes them back to the path they came from. What it does not
 * promise: encryption. Nothing here pretends otherwise.
 */
class SecretKeeperTest {

    private class MemoryIndex : SecretIndex {
        val items = mutableListOf<SecretFolder>()
        override fun all() = items.toList()
        override fun add(folder: SecretFolder) {
            items.removeAll { it.id == folder.id }
            items += folder
        }
        override fun remove(id: String) { items.removeAll { it.id == id } }
    }

    private class MemoryPayloads : SecretPayloads {
        val stored = mutableMapOf<String, MutableMap<String, ByteArray>>()
        override fun write(id: String, path: String, input: InputStream): Long {
            val bytes = input.readBytes()
            stored.getOrPut(id) { mutableMapOf() }[path] = bytes
            return bytes.size.toLong()
        }
        override fun read(id: String, path: String): InputStream =
            ByteArrayInputStream(stored[id]?.get(path) ?: ByteArray(0))
        override fun contents(id: String): List<SecretFile> =
            stored[id].orEmpty().map { (path, bytes) -> SecretFile(path, bytes.size.toLong()) }
        override fun drop(id: String, path: String) { stored[id]?.remove(path) }
        override fun clear(id: String) { stored.remove(id) }
    }

    private val index = MemoryIndex()
    private val payloads = MemoryPayloads()
    private val keeper = SecretKeeper(index, payloads)

    private val files = listOf(SecretFile("a.txt", 3), SecretFile("inner/b.txt", 4))

    private fun hide(passphrase: String = "open sesame"): SecretFolder? = keeper.hide(
        name = "Private",
        originalPath = "/storage/emulated/0/Private",
        originalName = "Private",
        passphrase = passphrase,
        gesture = SecretGesture.DOUBLE_TAP,
        tapFileName = "a.txt",
        files = files,
        open = { file -> ByteArrayInputStream(ByteArray(file.size.toInt()) { 7 }) },
    )

    @Test
    fun `hiding keeps the files and remembers where they came from`() {
        val folder = hide()!!
        assertEquals("/storage/emulated/0/Private", folder.originalPath)
        assertEquals(2, folder.files)
        assertEquals(7L, folder.bytes)
        assertEquals(2, payloads.contents(folder.id).size)
        assertEquals(folder.id, keeper.atPath("/storage/emulated/0/Private")?.id)
    }

    @Test
    fun `the passphrase opens it, and the phrase itself is not kept`() {
        val folder = hide()!!
        assertTrue(keeper.opens(folder.id, "open sesame"))
        assertFalse(keeper.opens(folder.id, "open sesamf"))
        assertFalse("the phrase is nowhere in what is stored", folder.passphraseHash.contains("sesame"))
    }

    @Test
    fun `a phrase too short is refused`() {
        assertNull(hide(passphrase = "abc"))
        assertTrue(keeper.folders().isEmpty())
    }

    @Test
    fun `revealing writes every file back and forgets the folder`() {
        val folder = hide()!!
        val written = mutableMapOf<String, Int>()
        val back = keeper.reveal(folder.id) { path, input ->
            written[path] = input.readBytes().size
            true
        }
        assertEquals(2, back)
        assertEquals(
            mapOf("/storage/emulated/0/Private/a.txt" to 3, "/storage/emulated/0/Private/inner/b.txt" to 4),
            written,
        )
        assertNull("the folder is no longer hidden", keeper.folder(folder.id))
        assertTrue(payloads.stored.isEmpty())
    }

    @Test
    fun `a reveal that fails keeps the folder hidden`() {
        val folder = hide()!!
        val back = keeper.reveal(folder.id) { _, _ -> false }
        assertEquals(0, back)
        assertEquals(folder.id, keeper.folder(folder.id)?.id)
        assertEquals(2, payloads.contents(folder.id).size)
    }

    @Test
    fun `taking one file out keeps the rest hidden`() {
        val folder = hide()!!
        val out = keeper.takeOut(folder.id, listOf("a.txt"))
        assertEquals(1, out.size)
        assertEquals("/storage/emulated/0/Private/a.txt", out[0].destination)

        keeper.tookOut(folder.id, listOf("a.txt"))

        val left = keeper.contents(folder.id).map { it.path }
        assertEquals(listOf("inner/b.txt"), left)
        val again = keeper.folder(folder.id)!!
        assertEquals(1, again.files)
        assertEquals(4L, again.bytes)
    }

    @Test
    fun `taking the last file out forgets the folder`() {
        val folder = hide()!!
        keeper.tookOut(folder.id, listOf("a.txt", "inner/b.txt"))
        assertNull(keeper.folder(folder.id))
        assertTrue(payloads.stored[folder.id].isNullOrEmpty())
    }

    @Test
    fun `a file that stayed behind can be taken out later`() {
        val folder = hide()!!
        keeper.tookOut(folder.id, listOf("a.txt"))
        val out = keeper.takeOut(folder.id, listOf("a.txt", "inner/b.txt"))
        assertEquals(listOf("inner/b.txt"), out.map { it.path })
    }

    @Test
    fun `taking out a path that is not there does nothing`() {
        val folder = hide()!!
        assertTrue(keeper.takeOut(folder.id, listOf("missing.txt")).isEmpty())
        keeper.tookOut(folder.id, emptyList())
        assertEquals(2, keeper.folder(folder.id)!!.files)
    }

    @Test
    fun `a gesture in the parent finds the child bound to it`() {
        val folder = hide()!!
        assertEquals(
            folder.id,
            keeper.atParent("/storage/emulated/0", SecretGesture.DOUBLE_TAP, "a.txt")?.id,
        )
        // The same gesture on another file, or another gesture, is not this child.
        assertNull(keeper.atParent("/storage/emulated/0", SecretGesture.DOUBLE_TAP, "other.txt"))
        assertNull(keeper.atParent("/storage/emulated/0", SecretGesture.TOP))
        // And the folder the child came out of is not where the gesture is made.
        assertNull(keeper.atParent("/storage/emulated/0/Private", SecretGesture.DOUBLE_TAP, "a.txt"))
    }

    @Test
    fun `one parent holds a child on each gesture, and refuses a second on the same one`() {
        val onFile = hide()!!
        val onTop = keeper.hide(
            name = "Second",
            originalPath = "/storage/emulated/0/Second",
            originalName = "Second",
            passphrase = "open sesame",
            gesture = SecretGesture.TOP,
            tapFileName = null,
            files = files,
            open = { file -> ByteArrayInputStream(ByteArray(file.size.toInt()) { 7 }) },
            now = onFile.hiddenAt + 1000,
        )!!
        assertEquals(onTop.id, keeper.atParent("/storage/emulated/0", SecretGesture.TOP)?.id)
        assertEquals(
            onFile.id,
            keeper.atParent("/storage/emulated/0", SecretGesture.DOUBLE_TAP, "a.txt")?.id,
        )

        // A second child on the same gesture would make the first unreachable.
        val refused = keeper.hide(
            name = "Third",
            originalPath = "/storage/emulated/0/Third",
            originalName = "Third",
            passphrase = "open sesame",
            gesture = SecretGesture.TOP,
            tapFileName = null,
            files = files,
            open = { file -> ByteArrayInputStream(ByteArray(file.size.toInt()) { 7 }) },
            now = onFile.hiddenAt + 2000,
        )
        assertNull(refused)
        assertEquals(2, index.items.size)
    }
}
