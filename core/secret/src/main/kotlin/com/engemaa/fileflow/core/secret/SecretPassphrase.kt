package com.engemaa.fileflow.core.secret

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Turning a passphrase into something safe to keep.
 *
 * Only a salted hash is stored, so the phrase itself is never written anywhere, and a
 * guess costs the time the hash takes rather than the time a comparison takes.
 */
object SecretPassphrase {

    private const val ITERATIONS = 20_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    /** A fresh salt, in the form the folder stores it. */
    fun newSalt(random: SecureRandom = SecureRandom()): String {
        val bytes = ByteArray(SALT_BYTES)
        random.nextBytes(bytes)
        return bytes.toHex()
    }

    /** The hash of [passphrase] with [salt], in the form the folder stores it. */
    fun hash(passphrase: String, salt: String): String {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt.fromHex(), ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return try {
            factory.generateSecret(spec).encoded.toHex()
        } finally {
            spec.clearPassword()
        }
    }

    /** Whether [passphrase] is the one behind [folder]. */
    fun matches(folder: SecretFolder, passphrase: String): Boolean {
        val attempt = hash(passphrase, folder.salt)
        // A comparison that does not stop at the first wrong byte.
        return MessageDigest.isEqual(attempt.toByteArray(), folder.passphraseHash.toByteArray())
    }

    /** Whether a phrase is worth accepting: long enough to mean something, not blank. */
    fun acceptable(passphrase: String): Boolean = passphrase.trim().length >= 4

    private fun ByteArray.toHex(): String = joinToString("") { byte ->
        "%02x".format(byte)
    }

    private fun String.fromHex(): ByteArray {
        val clean = trim()
        require(clean.length % 2 == 0) { "not a hex string" }
        return ByteArray(clean.length / 2) { index ->
            clean.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }
}
