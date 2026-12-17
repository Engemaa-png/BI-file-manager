package com.engemaa.fileflow.app

import java.io.ByteArrayInputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.engemaa.fileflow.app.automation.sha256Of
import com.engemaa.fileflow.app.automation.sha256OfFile

/**
 * The hash a picked file fills in.
 *
 * It has to be the same number the contents condition compares against, or a rule built by
 * picking a file would never match that file.
 */
class HashPickTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the hash of a stream is the SHA-256 of its bytes`() {
        // The published SHA-256 of "abc".
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            sha256Of(ByteArrayInputStream("abc".toByteArray())),
        )
    }

    @Test
    fun `an empty stream has the hash of nothing`() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            sha256Of(ByteArrayInputStream(ByteArray(0))),
        )
    }

    @Test
    fun `a stream that cannot be read has no hash`() {
        val broken = object : java.io.InputStream() {
            override fun read(): Int = throw java.io.IOException("gone")
        }
        assertNull(sha256Of(broken))
    }

    @Test
    fun `a file and its stream give the same hash, and it is lower-case hex`() {
        val target = folder.newFile("note.txt")
        target.writeText("abc")
        val hash = sha256OfFile(target)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hash)
        assertEquals(hash, target.inputStream().use { sha256Of(it) })
        assertEquals(hash, hash!!.lowercase())
        assertNull(sha256OfFile(File(folder.root, "not-here.txt")))
    }
}
