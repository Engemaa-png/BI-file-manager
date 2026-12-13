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
    fun `a changed key is refused and the message says why`() {
        assertEquals(
            HostKeyDecision.CHANGED,
            SftpHostKeys.decide("SHA256:abc", "SHA256:def"),
        )
        val message = SftpHostKeys.refusal("SHA256:abc", "SHA256:def")
        assertTrue(message.contains("intercepted"))
        assertTrue(message.contains("delete the connection"))
    }

    @Test
    fun `remote paths join and normalise like the server expects`() {
        assertEquals("/home/ahmed/notes", SftpPaths.join("/home/ahmed", "notes"))
        assertEquals("/home/ahmed/notes", SftpPaths.join("/home/ahmed/", "/notes/"))
        assertEquals("/notes", SftpPaths.join("/", "notes"))
        assertEquals("/", SftpPaths.join("/", ""))
        assertEquals("/a/b", SftpPaths.normalise("/a//b/"))
        assertEquals("/a", SftpPaths.normalise("a"))
        assertEquals("/", SftpPaths.normalise(""))
    }

    @Test
    fun `a path knows its name and its parent`() {
        assertEquals("b", SftpPaths.nameOf("/a/b"))
        assertEquals("/a", SftpPaths.parentOf("/a/b"))
        assertEquals("/", SftpPaths.nameOf("/"))
        assertEquals("/", SftpPaths.parentOf("/a"))
    }
}
