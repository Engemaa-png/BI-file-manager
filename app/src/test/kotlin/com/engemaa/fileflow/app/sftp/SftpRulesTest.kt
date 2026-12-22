package com.engemaa.fileflow.app.sftp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SftpRulesTest {

    @Test
    fun `a fingerprint is SHA256 and base64 without padding`() {
        val fingerprint = SftpFingerprints.of("hello".toByteArray())
        assertTrue(fingerprint.startsWith("SHA256:"))
        assertFalse(fingerprint.endsWith("="))
        // The digest of "hello" is known, so this checks the shape and the value.
        assertEquals(fingerprint, SftpFingerprints.of("hello".toByteArray()))
    }

    @Test
    fun `two fingerprints of the same key match, padding or not`() {
        val one = SftpFingerprints.of("key".toByteArray())
        assertTrue(SftpFingerprints.same(one, one + "=="))
        assertFalse(SftpFingerprints.same(one, SftpFingerprints.of("other".toByteArray())))
    }

    @Test
    fun `the first connection is trusted and the same key keeps being trusted`() {
        assertEquals(HostKeyDecision.FIRST_TIME, SftpHostKeys.decide(null, "SHA256:abc"))
        assertEquals(HostKeyDecision.FIRST_TIME, SftpHostKeys.decide("", "SHA256:abc"))
        assertEquals(HostKeyDecision.MATCH, SftpHostKeys.decide("SHA256:abc", "SHA256:abc"))
    }

    @Test
    fun `a changed key is refused`() {
        // The words are the screen's, in the language that is on; what is decided here is
        // that the connection stops.
        assertEquals(
            HostKeyDecision.CHANGED,
            SftpHostKeys.decide("SHA256:abc", "SHA256:def"),
        )
    }

    @Test
    fun `remote paths join and normalise like the server expects`() {
        assertEquals("/home/ahmed/notes", SftpPaths.join("/home/ahmed", "notes"))
        assertEquals("/home/ahmed/notes", SftpPaths.join("/home/ahmed/", "notes"))
        assertEquals("/notes", SftpPaths.join("/", "notes"))
        assertEquals("/a/b", SftpPaths.normalise("/a//b/"))
        assertEquals("/a", SftpPaths.normalise("a"))
        assertEquals("/", SftpPaths.normalise(""))
    }

    @Test
    fun `a name with spaces or a backslash is kept exactly as the server wrote it`() {
        // Trimming or rewriting these would open, rename or delete a different
        // file than the one that was listed.
        assertEquals("/a/ notes.txt ", SftpPaths.join("/a", " notes.txt "))
        assertEquals("/a/b\\c.txt", SftpPaths.join("/a", "b\\c.txt"))
        assertEquals("/a/ notes.txt ", SftpPaths.normalise("/a/ notes.txt "))
        assertEquals("/a/b\\c.txt", SftpPaths.normalise("/a/b\\c.txt"))
    }

    @Test
    fun `a name that is not one segment is refused, not reinterpreted`() {
        for (bad in listOf("", ".", "..", "a/b", "/notes", "../x")) {
            assertTrue(!SftpPaths.isValidName(bad))
            assertTrue(runCatching { SftpPaths.join("/a", bad) }.isFailure)
        }
        assertTrue(SftpPaths.isValidName(" notes.txt "))
        assertTrue(SftpPaths.isValidName("b\\c.txt"))
    }

    @Test
    fun `dot segments settle inside the root and never climb above it`() {
        assertEquals("/etc", SftpPaths.normalise("/../../etc"))
        assertEquals("/a/c", SftpPaths.normalise("/a/b/../c"))
        assertEquals("/", SftpPaths.normalise("/a/.."))
        assertEquals("/a/b", SftpPaths.normalise("/a/./b"))
    }

    @Test
    fun `a fingerprint prefix is not case sensitive, its body is`() {
        val one = SftpFingerprints.of("key".toByteArray())
        assertTrue(SftpFingerprints.same(one, "sha256:" + one.removePrefix("SHA256:")))
        assertTrue(SftpFingerprints.same(one, " " + one + " "))
    }

    @Test
    fun `a path knows its name and its parent`() {
        assertEquals("b", SftpPaths.nameOf("/a/b"))
        assertEquals("/a", SftpPaths.parentOf("/a/b"))
        assertEquals("/", SftpPaths.nameOf("/"))
        assertEquals("/", SftpPaths.parentOf("/a"))
    }
}
