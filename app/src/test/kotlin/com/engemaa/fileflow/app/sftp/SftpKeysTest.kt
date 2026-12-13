package com.engemaa.fileflow.app.sftp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SftpKeysTest {

    private val openssh = """
        -----BEGIN OPENSSH PRIVATE KEY-----
        b3BlbnNzaC1rZXktdjEAAAAABG5vbmUAAAAEbm9uZQAAAAAAAAABAAAAMwAAAAtzc2gtZW
        -----END OPENSSH PRIVATE KEY-----
    """.trimIndent()

    private val rsa = """
        -----BEGIN RSA PRIVATE KEY-----
        MIIEowIBAAKCAQEA
        -----END RSA PRIVATE KEY-----
    """.trimIndent()

    private val rsaEncrypted = """
        -----BEGIN RSA PRIVATE KEY-----
        Proc-Type: 4,ENCRYPTED
        DEK-Info: AES-128-CBC,0123456789ABCDEF

        MIIEowIBAAKCAQEA
        -----END RSA PRIVATE KEY-----
    """.trimIndent()

    @Test
    fun `an OpenSSH key is recognised`() {
        assertEquals(KeyKind.OPENSSH, SftpKeys.kindOf(openssh))
        assertTrue(SftpKeys.looksLikePrivateKey(openssh))
    }

    @Test
    fun `a PEM RSA key is recognised`() {
        assertEquals(KeyKind.RSA, SftpKeys.kindOf(rsa))
    }

    @Test
    fun `something that is not a key is refused before it is saved`() {
        assertEquals(KeyKind.UNKNOWN, SftpKeys.kindOf("hello, this is a note"))
        assertTrue(!SftpKeys.looksLikePrivateKey("hello, this is a note"))
        assertEquals(KeyKind.UNKNOWN, SftpKeys.kindOf(""))
    }

    @Test
    fun `an encrypted PEM key says it needs a passphrase`() {
        assertEquals(PassphraseNeed.REQUIRED, SftpKeys.passphraseNeed(rsaEncrypted))
    }

    @Test
    fun `a plain PEM key says it does not`() {
        assertEquals(PassphraseNeed.NONE, SftpKeys.passphraseNeed(rsa))
    }

    @Test
    fun `the OpenSSH format is honest about not knowing`() {
        assertEquals(PassphraseNeed.UNKNOWN, SftpKeys.passphraseNeed(openssh))
    }

    @Test
    fun `the label prefers the file name`() {
        assertEquals("id_ed25519", SftpKeys.labelFor("id_ed25519", openssh))
        assertEquals("OpenSSH key", SftpKeys.labelFor(null, openssh))
        assertEquals("Key file", SftpKeys.labelFor("  ", "nothing"))
    }
}
