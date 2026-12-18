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
        override fun add(folder: SecretFolder) { items += folder }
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
}
