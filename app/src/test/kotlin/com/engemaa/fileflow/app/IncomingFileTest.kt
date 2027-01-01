package com.engemaa.fileflow.app

import android.content.Intent
import com.engemaa.fileflow.app.data.IncomingFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What another app handed over, and what Catfe does with it.
 *
 * He reported that a text file opened from outside the app did not reach the editor. The
 * rule that decides it is tested here, in the cases a phone actually sends: a provider that
 * knows the type and a uri with no name in it, a file manager that sends octet-stream with
 * the ending as the only clue, and the two types a note is sent as but that are not plain.
 */
class IncomingFileTest {

    @Test
    fun `a typed note with no name in the uri is text`() {
        // The Downloads provider hands over "msf:1000000123" with text/plain.
        assertTrue(IncomingFile.isText("text/plain", "msf:1000000123"))
        assertTrue(IncomingFile.isText("text/plain", "document:1234"))
    }

    @Test
    fun `a note sent as another text type is still text`() {
        assertTrue(IncomingFile.isText("text/markdown", "document:12"))
        assertTrue(IncomingFile.isText("text/x-markdown", "document:12"))
        assertTrue(IncomingFile.isText("text/csv", "document:12"))
        assertTrue(IncomingFile.isText("text/html", "document:12"))
        assertTrue(IncomingFile.isText("application/json", "document:12"))
        assertTrue(IncomingFile.isText("application/xml", "document:12"))
    }

    @Test
    fun `a name is enough when the type says nothing`() {
        assertTrue(IncomingFile.isText("application/octet-stream", "note.txt"))
        assertTrue(IncomingFile.isText(null, "note.md"))
        assertTrue(IncomingFile.isText(null, "path/to/letter.MD"))
    }

    @Test
    fun `an archive is an archive and not a text`() {
        assertTrue(IncomingFile.isArchive("application/zip", "download"))
        assertTrue(IncomingFile.isArchive("application/octet-stream", "backup.7z"))
        assertFalse(IncomingFile.isText("application/zip", "download"))
        assertFalse(IncomingFile.isText("application/octet-stream", "backup.zip"))
    }

    @Test
    fun `a picture or a song is left alone`() {
        assertFalse(IncomingFile.isText("image/jpeg", "photo.jpg"))
        assertFalse(IncomingFile.isText("audio/mpeg", "song.mp3"))
        assertFalse(IncomingFile.isText(null, null))
    }

    @Test
    fun `only a view intent is one to open`() {
        assertTrue(IncomingFile.isView(Intent.ACTION_VIEW))
        assertFalse(IncomingFile.isView(Intent.ACTION_SEND))
        assertFalse(IncomingFile.isView(null))
    }

    @Test
    fun `a cat file is a rule, not a note`() {
        assertTrue(IncomingFile.isScript("old-apks.cat"))
        assertTrue(IncomingFile.isScript("/storage/emulated/0/Download/old-apks.cat"))
        assertFalse(IncomingFile.isScript("note.txt"))
        assertFalse(IncomingFile.isText("text/plain", "old-apks.cat"))
    }

    // ---- what the file is, from its own bytes rather than from its label ----

    private fun bytes(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }

    private fun text(value: String): ByteArray = value.toByteArray(Charsets.UTF_8)

    @Test
    fun `a zip that arrived labelled octet-stream is still an archive`() {
        val head = bytes(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00)
        assertEquals(IncomingFile.Kind.ARCHIVE, IncomingFile.kindOf("application/octet-stream", "1234", head))
    }

    @Test
    fun `seven z, rar and tar are recognised by their own bytes`() {
        assertEquals(
            IncomingFile.Kind.ARCHIVE,
            IncomingFile.kindOf(null, null, bytes(0x37, 0x7A, 0xBC, 0xAF, 0x27, 0x1C)),
        )
        assertEquals(
            IncomingFile.Kind.ARCHIVE,
            IncomingFile.kindOf(null, null, bytes(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x01)),
        )
        // tar keeps its signature 257 bytes in.
        val tar = ByteArray(300)
        "ustar".toByteArray().copyInto(tar, 257)
        assertEquals(IncomingFile.Kind.ARCHIVE, IncomingFile.kindOf(null, "archive", tar))
    }

    @Test
    fun `a note that arrived labelled octet-stream reaches the editor`() {
        val head = text("# a note\nwith words in it\n")
        assertEquals(IncomingFile.Kind.TEXT, IncomingFile.kindOf("application/octet-stream", "1234", head))
    }

    @Test
    fun `a picture is named as one the app cannot open`() {
        val head = bytes(0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x10, 0x4A, 0x46, 0x49, 0x46)
        assertEquals(IncomingFile.Kind.UNKNOWN, IncomingFile.kindOf("image/jpeg", "photo.jpg", head))
    }

    @Test
    fun `arabic text is text, not binary`() {
        val head = text("ملاحظة عربية فيها كلام كتير")
        assertEquals(IncomingFile.Kind.TEXT, IncomingFile.kindOf(null, "1234", head))
    }

    @Test
    fun `a cat file is a rule whatever it contains`() {
        assertEquals(
            IncomingFile.Kind.SCRIPT,
            IncomingFile.kindOf("text/plain", "old-apks.cat", text("rule \"x\" { }")),
        )
    }

    @Test
    fun `no bytes at all still decides from the name`() {
        assertEquals(IncomingFile.Kind.ARCHIVE, IncomingFile.kindOf(null, "backup.zip", null))
        assertEquals(IncomingFile.Kind.TEXT, IncomingFile.kindOf(null, "note.txt", null))
        assertEquals(IncomingFile.Kind.UNKNOWN, IncomingFile.kindOf(null, null, null))
    }
}
