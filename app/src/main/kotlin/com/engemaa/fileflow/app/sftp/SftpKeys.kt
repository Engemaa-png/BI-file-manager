package com.engemaa.fileflow.app.sftp

import java.util.Base64

/** Which kind of private key a file holds, as far as its own header says. */
enum class KeyKind(val label: String) {
    OPENSSH("an OpenSSH key"),
    RSA("an RSA key in PEM form"),
    EC("an EC key in PEM form"),
    DSA("a DSA key in PEM form"),

    /** The PKCS#8 form openssl and most cloud providers hand out. */
    PKCS8("a PKCS#8 key"),
    PKCS8_ENCRYPTED("an encrypted PKCS#8 key"),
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
 * import cannot back up. The shape has to be whole, though - a matching BEGIN and
 * END with a body that decodes - or a truncated file is saved as a key and only
 * fails at the moment of signing in, where it looks like a wrong passphrase.
 *
 * Every kind named here is one the connection can actually read: the provider
 * parses with the aggregate OpenSSH-and-PEM reader, so a key accepted at import
 * is never refused at sign-in for its form alone.
 */
object SftpKeys {

    fun kindOf(text: String): KeyKind = parse(text)?.kind ?: KeyKind.UNKNOWN

    /** Whether this looks like a private key at all, before anything is saved. */
    fun looksLikePrivateKey(text: String): Boolean = kindOf(text) != KeyKind.UNKNOWN

    fun passphraseNeed(text: String): PassphraseNeed {
        val parsed = parse(text) ?: return PassphraseNeed.UNKNOWN
        return when (parsed.kind) {
            KeyKind.PKCS8_ENCRYPTED -> PassphraseNeed.REQUIRED
            KeyKind.PKCS8 -> PassphraseNeed.NONE
            // The OpenSSH form names its cipher inside the block: "none" for a
            // plain key, the cipher's name for an encrypted one. Reading it is
            // what stops an encrypted key being saved with no passphrase and
            // failing later as if the passphrase typed were wrong.
            KeyKind.OPENSSH -> openSshCipher(parsed.body)?.let { cipher ->
                if (cipher == "none") PassphraseNeed.NONE else PassphraseNeed.REQUIRED
            } ?: PassphraseNeed.UNKNOWN
            KeyKind.UNKNOWN -> PassphraseNeed.UNKNOWN
            // Traditional PEM says so in its headers, in a few spellings.
            else -> if (PEM_ENCRYPTED.containsMatchIn(parsed.headers)) {
                PassphraseNeed.REQUIRED
            } else {
                PassphraseNeed.NONE
            }
        }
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
            KeyKind.PKCS8, KeyKind.PKCS8_ENCRYPTED -> "PKCS#8 key"
            KeyKind.UNKNOWN -> "Key file"
        }
    }

    private class Parsed(val kind: KeyKind, val headers: String, val body: ByteArray)

    /**
     * The first whole key block in the text, or null. The first BEGIN line
     * decides the kind - a header mentioned later, in a comment or a second
     * block, does not rename the key that is actually there.
     */
    private fun parse(text: String): Parsed? {
        val lines = text.lines().map { it.trim() }
        val begin = lines.indexOfFirst { BEGIN.matches(it) }
        if (begin < 0) return null
        val label = BEGIN.matchEntire(lines[begin])!!.groupValues[1]
        val kind = when (label) {
            "OPENSSH PRIVATE KEY" -> KeyKind.OPENSSH
            "RSA PRIVATE KEY" -> KeyKind.RSA
            "EC PRIVATE KEY" -> KeyKind.EC
            "DSA PRIVATE KEY" -> KeyKind.DSA
            "PRIVATE KEY" -> KeyKind.PKCS8
            "ENCRYPTED PRIVATE KEY" -> KeyKind.PKCS8_ENCRYPTED
            else -> return null
        }
        val end = (begin + 1 until lines.size).firstOrNull { lines[it] == "-----END $label-----" }
            ?: return null
        val inside = lines.subList(begin + 1, end)
        // PEM headers (Proc-Type, DEK-Info) sit above a blank line; the rest is
        // base64. A line that is neither makes the block not a key.
        val headers = StringBuilder()
        val base64 = StringBuilder()
        var inHeaders = true
        for (line in inside) {
            when {
                line.isEmpty() -> inHeaders = false
                inHeaders && ':' in line && !BASE64.matches(line) -> headers.append(line).append('\n')
                BASE64.matches(line) -> {
                    inHeaders = false
                    base64.append(line)
                }
                else -> return null
            }
        }
        if (base64.isEmpty()) return null
        val body = runCatching { Base64.getDecoder().decode(base64.toString()) }.getOrNull()
            ?: return null
        if (body.isEmpty()) return null
        return Parsed(kind, headers.toString(), body)
    }

    /**
     * The cipher an OpenSSH key block names, or null when the block cannot be
     * read that far. The block opens with the magic "openssh-key-v1" and a
     * zero byte, then the cipher name as a length-prefixed string.
     */
    private fun openSshCipher(body: ByteArray): String? {
        val magic = "openssh-key-v1\u0000".toByteArray(Charsets.US_ASCII)
        if (body.size < magic.size + 4) return null
        if (!body.copyOfRange(0, magic.size).contentEquals(magic)) return null
        var at = magic.size
        val length = ((body[at].toInt() and 0xff) shl 24) or
            ((body[at + 1].toInt() and 0xff) shl 16) or
            ((body[at + 2].toInt() and 0xff) shl 8) or
            (body[at + 3].toInt() and 0xff)
        at += 4
        if (length < 0 || length > 64 || at + length > body.size) return null
        return String(body, at, length, Charsets.US_ASCII)
    }

    private val BEGIN = Regex("""-----BEGIN ([A-Z0-9 ]+)-----""")
    private val BASE64 = Regex("""[A-Za-z0-9+/=]+""")
    private val PEM_ENCRYPTED = Regex(
        """(?im)^\s*(Proc-Type\s*:\s*4\s*,\s*ENCRYPTED|DEK-Info\s*:)""",
    )
}
