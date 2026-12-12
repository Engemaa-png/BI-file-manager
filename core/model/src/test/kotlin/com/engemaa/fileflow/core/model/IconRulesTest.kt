package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IconRulesTest {

    private fun file(
        name: String,
        directory: Boolean = false,
        id: String = "id-" + name,
        provider: String = "filesystem",
    ) = StorageFile(
        id = id,
        name = name,
        parentId = "root",
        isDirectory = directory,
        size = null,
        modifiedAt = null,
        mimeType = null,
        providerId = provider,
    )

    @Test
    fun `an item icon wins over the extension icon`() {
        val overrides = IconOverrides(
            byItem = mapOf(IconRules.itemKey("filesystem", "id-notes.txt") to FileIconChoice.Builtin(FileIconKey.STAR)),
            byExtension = mapOf("txt" to FileIconChoice.Builtin(FileIconKey.BOOK)),
        )

        assertEquals(FileIconChoice.Builtin(FileIconKey.STAR), IconRules.resolve(file("notes.txt"), overrides))
    }

    @Test
    fun `the extension icon applies to every file with that extension`() {
        val overrides = IconOverrides(byExtension = mapOf("txt" to FileIconChoice.Builtin(FileIconKey.BOOK)))

        assertEquals(FileIconChoice.Builtin(FileIconKey.BOOK), IconRules.resolve(file("notes.txt"), overrides))
        assertEquals(FileIconChoice.Builtin(FileIconKey.BOOK), IconRules.resolve(file("NOTES.TXT"), overrides))
        assertNull(IconRules.resolve(file("notes.md"), overrides))
    }

    @Test
    fun `a folder icon is stored under the empty extension`() {
        val overrides = IconOverrides(byExtension = mapOf("" to FileIconChoice.Builtin(FileIconKey.HEART)))

        assertEquals(FileIconChoice.Builtin(FileIconKey.HEART), IconRules.resolve(file("Photos", directory = true), overrides))
        assertEquals("", IconRules.extensionKey("Photos", isDirectory = true))
    }

    @Test
    fun `an id from another provider does not pick up the icon`() {
        val overrides = IconOverrides(
            byItem = mapOf(IconRules.itemKey("saf", "id-notes.txt") to FileIconChoice.Builtin(FileIconKey.LOCK)),
        )

        assertNull(IconRules.resolve(file("notes.txt"), overrides))
        assertEquals(
            FileIconChoice.Builtin(FileIconKey.LOCK),
            IconRules.resolve(file("notes.txt", provider = "saf"), overrides),
        )
    }

    @Test
    fun `no choice at all leaves the built-in icon`() {
        assertNull(IconRules.resolve(file("notes.txt"), IconOverrides()))
    }

    @Test
    fun `a picture can be an icon`() {
        val picture = FileIconChoice.Picture("content://media/picked/42")
        val overrides = IconOverrides(
            byItem = mapOf(IconRules.itemKey("filesystem", "id-notes.txt") to picture),
        )

        assertEquals(picture, IconRules.resolve(file("notes.txt"), overrides))
    }

    @Test
    fun `a choice survives a round trip through text`() {
        val choices = FileIconKey.entries.map { FileIconChoice.Builtin(it) } +
            FileIconChoice.Picture("content://media/picked/42")
        choices.forEach { choice ->
            assertEquals(choice, FileIconChoice.decode(choice.encode()))
        }
        // What older versions stored: a bare icon name.
        assertEquals(FileIconChoice.Builtin(FileIconKey.STAR), FileIconChoice.decode("STAR"))
        assertNull(FileIconChoice.decode("nonsense"))
        assertNull(FileIconChoice.decode(null))
        assertNull(FileIconChoice.decode("picture:"))
    }

    @Test
    fun `an icon name survives a round trip through text`() {
        FileIconKey.entries.forEach { key ->
            assertEquals(key, FileIconKey.fromName(key.name))
        }
        assertEquals(FileIconKey.STAR, FileIconKey.fromName("star"))
        assertNull(FileIconKey.fromName("nonsense"))
        assertNull(FileIconKey.fromName(null))
    }
}
