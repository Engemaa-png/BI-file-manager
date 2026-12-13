package com.engemaa.fileflow.app.sftp

/** Which kind of private key a file holds, as far as its own header says. */
enum class KeyKind(val label: String) {
    OPENSSH("an OpenSSH key"),
    RSA("an RSA key in PEM form"),
    EC("an EC key in PEM form"),
    DSA("a DSA key in PEM form"),
    UNKNOWN("a key this app cannot read"),
}

/** Whether a key needs a passphrase, as far as the file itself says. */
enum class PassphraseNeed {
    /** The file says it is encrypted. */
    REQUIRED,

    /** The file says nothing about it, so only trying will tell. */
    UNKNOWN,

    /** A form that carries its own header saying it is not encrypted. */
    NONE,
}

/**
 * What an imported private key file is, judged by its own header.
 *
 * This is a shape check, not a decryption: whether the key actually opens is
 * proved when a connection uses it, and saying otherwise here would be a claim the
 * import cannot back up.
 */
object SftpKeys {

    fun kindOf(text: String): KeyKind {
        val trimmed = text.trim()
        return when {
            trimmed.contains("-----BEGIN OPENSSH PRIVATE KEY-----") -> KeyKind.OPENSSH
            trimmed.contains("-----BEGIN RSA PRIVATE KEY-----") -> KeyKind.RSA
            trimmed.contains("-----BEGIN EC PRIVATE KEY-----") -> KeyKind.EC
            trimmed.contains("-----BEGIN DSA PRIVATE KEY-----") -> KeyKind.DSA
            else -> KeyKind.UNKNOWN
        }
    }

    /** Whether this looks like a private key at all, before anything is saved. */
    fun looksLikePrivateKey(text: String): Boolean = kindOf(text) != KeyKind.UNKNOWN

    fun passphraseNeed(text: String): PassphraseNeed = when {
        text.contains("Proc-Type: 4,ENCRYPTED") -> PassphraseNeed.REQUIRED
        // The OpenSSH format keeps the cipher inside the block, so the header
        // cannot say. Pretending to know would either demand a passphrase that is
        // not needed or skip one that is.
        kindOf(text) == KeyKind.OPENSSH -> PassphraseNeed.UNKNOWN
        kindOf(text) == KeyKind.UNKNOWN -> PassphraseNeed.UNKNOWN
        else -> PassphraseNeed.NONE
    }

    /** A short label for the imported key, so a saved connection can name it. */
    fun labelFor(fileName: String?, text: String): String {
        val named = fileName?.trim().orEmpty()
        if (named.isNotEmpty()) return named
        return when (kindOf(text)) {
            KeyKind.OPENSSH -> "OpenSSH key"
            KeyKind.RSA -> "RSA key"
            KeyKind.EC -> "EC key"
            KeyKind.DSA -> "DSA key"
            KeyKind.UNKNOWN -> "Key file"
        }
    }
}
