package com.engemaa.fileflow.app

import android.content.Intent
import com.engemaa.fileflow.app.data.IncomingFile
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
}
