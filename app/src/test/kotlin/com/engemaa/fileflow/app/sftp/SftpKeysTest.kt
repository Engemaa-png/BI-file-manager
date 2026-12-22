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
    fun `an unencrypted OpenSSH key says it needs no passphrase`() {
        // The sample's cipher name is "none", which the format does record.
        assertEquals(PassphraseNeed.NONE, SftpKeys.passphraseNeed(openssh))
    }

    @Test
    fun `an encrypted OpenSSH key says it needs its passphrase`() {
        // Same shape, with the cipher name "aes256-ctr" where "none" was.
        val encrypted = """
            -----BEGIN OPENSSH PRIVATE KEY-----
            b3BlbnNzaC1rZXktdjEAAAAACmFlczI1Ni1jdHIAAAAGYmNyeXB0AAAAGAAAAB
            -----END OPENSSH PRIVATE KEY-----
        """.trimIndent()
        assertEquals(PassphraseNeed.REQUIRED, SftpKeys.passphraseNeed(encrypted))
    }

    @Test
    fun `PKCS8 keys are recognised, encrypted or not`() {
        val plain = """
            -----BEGIN PRIVATE KEY-----
            MIIEowIBAAKCAQEA
            -----END PRIVATE KEY-----
        """.trimIndent()
        val encrypted = """
            -----BEGIN ENCRYPTED PRIVATE KEY-----
            MIIEowIBAAKCAQEA
            -----END ENCRYPTED PRIVATE KEY-----
        """.trimIndent()
        assertEquals(KeyKind.PKCS8, SftpKeys.kindOf(plain))
        assertEquals(PassphraseNeed.NONE, SftpKeys.passphraseNeed(plain))
        assertEquals(KeyKind.PKCS8_ENCRYPTED, SftpKeys.kindOf(encrypted))
        assertEquals(PassphraseNeed.REQUIRED, SftpKeys.passphraseNeed(encrypted))
    }

    @Test
    fun `a truncated or mismatched key is refused at import, not at sign-in`() {
        assertEquals(
            KeyKind.UNKNOWN,
            SftpKeys.kindOf("-----BEGIN OPENSSH PRIVATE KEY-----\nb3BlbnNzaA=="),
        )
        assertEquals(
            KeyKind.UNKNOWN,
            SftpKeys.kindOf(
                "-----BEGIN RSA PRIVATE KEY-----\nMIIEowIBAAKCAQEA\n" +
                    "-----END EC PRIVATE KEY-----",
            ),
        )
        assertEquals(
            KeyKind.UNKNOWN,
            SftpKeys.kindOf(
                "-----BEGIN RSA PRIVATE KEY-----\nnot base64!!\n" +
                    "-----END RSA PRIVATE KEY-----",
            ),
        )
    }

    @Test
    fun `an encrypted PEM header is recognised in its spacing variants`() {
        val spaced = rsaEncrypted.replace("Proc-Type: 4,ENCRYPTED", "Proc-Type: 4, ENCRYPTED")
        assertEquals(PassphraseNeed.REQUIRED, SftpKeys.passphraseNeed(spaced))
    }

    @Test
    fun `the label prefers the file name`() {
        assertEquals("id_ed25519", SftpKeys.labelFor("id_ed25519", openssh))
        assertEquals("OpenSSH key", SftpKeys.labelFor(null, openssh))
        assertEquals("Key file", SftpKeys.labelFor("  ", "nothing"))
    }
}
