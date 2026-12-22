package com.engemaa.fileflow.app.sftp

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.net.IDN
import java.security.KeyStore
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject

/**
 * The seam over encryption, so the store can be tested without a Keystore.
 *
 * A JVM unit test has no Android Keystore, so the real box cannot be exercised
 * there. Keeping the encryption behind this interface means the store's own rules
 * - what is kept, what is deleted, what is never returned by a list - are tested
 * for real, and the Keystore path is the only part that is compiled and reasoned
 * about rather than run.
 *
 * [aad] binds a sealed secret to the connection it belongs to: a ciphertext
 * copied into another connection's slot, or left behind when a connection is
 * pointed at a different server, does not open there.
 */
interface SecretBox {
    fun seal(plain: String, aad: String = ""): String
    fun open(sealed: String, aad: String = ""): String?
    /** Deletes the key itself, so anything already sealed becomes unreadable. */
    fun destroy()
}

/**
 * Encryption with a key that lives in the Android Keystore and cannot be read out.
 *
 * AES-GCM with a random IV per secret: the ciphertext and its IV are stored, the
 * key is not, and it never leaves the Keystore. That means a copy of the app's
 * private files - a backup, a rooted device, an extracted data directory - yields
 * ciphertext that cannot be opened anywhere else.
 *
 * What it does not cover: on a phone that is unlocked and rooted, code running as
 * this app can ask the Keystore to decrypt, because that is what the app itself
 * does. This protects the password at rest, not the phone from its owner's own
 * device.
 */
class KeystoreSecretBox : SecretBox {

    override fun seal(plain: String, aad: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key(create = true)!!)
        if (aad.isNotEmpty()) cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        return Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    override fun open(sealed: String, aad: String): String? = try {
        val parts = sealed.split(":")
        // Opening never creates a key: a missing key means the secret is gone,
        // and minting a fresh one here would only disguise that.
        val existing = key(create = false)
        if (parts.size != 2 || existing == null) {
            null
        } else {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, existing, GCMParameterSpec(TAG_BITS, iv))
            if (aad.isNotEmpty()) cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }
    } catch (error: Exception) {
        // A key that is gone, a blob from another install, a wiped keystore: all of
        // them mean "cannot open", never "here is something".
        null
    }

    override fun destroy() {
        synchronized(KEY_LOCK) {
            runCatching { keyStore().deleteEntry(ALIAS) }
        }
    }

    /**
     * The sealing key, created on first use. Creation is locked and checked
     * twice: two threads sealing at once must end up with the one key, or the
     * second generation replaces the first and everything sealed with it
     * becomes unreadable.
     */
    private fun key(create: Boolean): SecretKey? {
        fun existing(): SecretKey? =
            (keyStore().getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        existing()?.let { return it }
        if (!create) return null
        return synchronized(KEY_LOCK) {
            existing() ?: run {
                val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
                generator.init(
                    KeyGenParameterSpec.Builder(
                        ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build(),
                )
                generator.generateKey()
            }
        }
    }

    private fun keyStore(): KeyStore =
        KeyStore.getInstance(PROVIDER).apply { load(null) }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "catfe-sftp"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128

        /** One lock for the one key, however many boxes are made. */
        val KEY_LOCK = Any()
    }
}

/**
 * The little bit of storage the connection store needs, so its rules can be tested
 * without Android. Two of these in the app: one for the list, one for the sealed
 * passwords, kept apart on purpose.
 */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
    fun clear()
    fun keys(): Set<String>
}

/**
 * The real one: a private SharedPreferences file.
 *
 * Writes commit rather than apply. These are credentials and the list that
 * names them: a deletion or a "forget everything" that only reached the disk
 * when the system got round to it could come back after the process died,
 * with the sealing key already destroyed and the ciphertext undecryptable.
 */
class PreferencesKeyValue(
    private val preferences: android.content.SharedPreferences,
) : KeyValueStore {
    override fun getString(key: String): String? =
        runCatching { preferences.getString(key, null) }.getOrNull()
    override fun putString(key: String, value: String) {
        preferences.edit().putString(key, value).commit()
    }
    override fun remove(key: String) {
        preferences.edit().remove(key).commit()
    }
    override fun clear() {
        preferences.edit().clear().commit()
    }
    override fun keys(): Set<String> = preferences.all.keys
}

/** How a connection signs in. One method at a time, so a failure has one cause. */
enum class SftpAuth { PASSWORD, KEY }

/** One saved connection. Never holds the password: that lives sealed, by id. */
data class SftpConnection(
    val id: String,
    val name: String,
    val host: String,
    val port: Int = 22,
    val user: String,
    val auth: SftpAuth = SftpAuth.PASSWORD,
    /** What the imported key is called, so the screen can name it without showing it. */
    val keyLabel: String? = null,
    /** Whether the imported key was saved with a passphrase of its own. */
    val keyHasPassphrase: Boolean = false,
    /** The folder the browser opens on this server, or empty for the top folder. */
    val startPath: String = "",
    /** The host key fingerprint this connection first saw, if it has connected. */
    val fingerprint: String? = null,
    val lastUsedAt: Long? = null,
) {
    /** Deliberately without the password: this is what a log line may print. */
    override fun toString(): String = "SftpConnection($name, $user@$host:$port)"
}

/**
 * A server address as a person pastes it, read as the host and port it means:
 * a scheme, a user name, brackets around an IPv6 address and a trailing path
 * are all things people copy from somewhere else, and none of them is part of
 * the host. A unicode host name is written the way DNS asks for it.
 */
object SftpAddress {

    /** The host alone, or null when what was typed cannot be one. */
    fun hostOf(typed: String): String? = parse(typed)?.first

    /**
     * The host and the port written with it, if any. A port in the address
     * ("example.com:2222") is read out so it lands in the port field instead
     * of making the host unfindable.
     */
    fun parse(typed: String): Pair<String, Int?>? {
        var text = typed.trim()
        if (text.isEmpty()) return null
        text.substringAfter("://", missingDelimiterValue = "").let { rest ->
            if (rest.isNotEmpty()) text = rest
        }
        // A path after the host is not part of the address.
        text = text.substringBefore('/')
        // user@host: the user has a field of its own.
        if ('@' in text) text = text.substringAfterLast('@')
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null

        var port: Int? = null
        val host = if (text.startsWith("[")) {
            val close = text.indexOf(']')
            if (close < 0) return null
            val after = text.substring(close + 1)
            if (after.isNotEmpty()) {
                if (!after.startsWith(":")) return null
                port = after.substring(1).toIntOrNull() ?: return null
            }
            text.substring(1, close)
        } else if (text.count { it == ':' } == 1) {
            val maybePort = text.substringAfter(':').toIntOrNull()
            if (maybePort != null) {
                port = maybePort
                text.substringBefore(':')
            } else {
                // "example.com:ssh" is a port that is not a number, not a
                // host with a colon in it.
                return null
            }
        } else {
            // Several colons: an IPv6 address written without brackets.
            text
        }
        if (host.isEmpty()) return null
        if (port != null && port !in 1..65535) return null
        val ascii = if (host.all { it.code < 128 }) {
            host
        } else {
            runCatching { IDN.toASCII(host) }.getOrNull() ?: return null
        }
        return ascii to port
    }
}

/**
 * The saved connections, and their passwords kept apart and sealed.
 *
 * Two files, because they are two different kinds of thing: the connection list is
 * ordinary settings, and the passwords are ciphertext that only the Keystore on
 * this device can open. Deleting a connection deletes its ciphertext; deleting the
 * last one also destroys the key, so nothing sealed survives with nothing left to
 * open it.
 *
 * Every change is made under one lock, shared by every store in the process:
 * the list is read, changed and written back, and two of those interleaved -
 * a sign-in dating a connection while the editor saves it - would lose one
 * change or bring a deleted connection back.
 */
class SftpConnectionStore(
    private val connections: KeyValueStore,
    private val secrets: KeyValueStore,
    private val box: SecretBox,
) {

    constructor(context: Context, box: SecretBox = KeystoreSecretBox()) : this(
        PreferencesKeyValue(
            context.applicationContext.getSharedPreferences("sftp-connections", Context.MODE_PRIVATE),
        ),
        PreferencesKeyValue(
            context.applicationContext.getSharedPreferences("sftp-secrets", Context.MODE_PRIVATE),
        ),
        box,
    )

    /** The list as stored, and whether it could not be read at all. */
    private class Stored(val list: List<SftpConnection>, val unreadable: Boolean)

    private fun readStored(): Stored {
        val stored = connections.getString(KEY_LIST) ?: return Stored(emptyList(), false)
        val array = runCatching { JSONArray(stored) }.getOrNull()
            ?: return Stored(emptyList(), true)
        val seen = mutableSetOf<String>()
        val list = (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { decode(it) }
        }.filter { seen.add(it.id) }
        return Stored(list, false)
    }

    fun all(): List<SftpConnection> = synchronized(LOCK) { readStored().list }

    fun find(id: String): SftpConnection? = all().firstOrNull { it.id == id }

    /**
     * Saves a connection. [password] null keeps whatever was there; an empty
     * password is a password, and is kept as one.
     *
     * Pointing a connection at a different server, or changing how it signs
     * in, does not carry the old secret across: the password kept for one
     * host is never sent to another, and a key left behind by a switch to
     * password sign-in is deleted rather than kept sealed for ever. The
     * remembered host key goes with the old address for the same reason -
     * keeping it would refuse the new server for ever, with no way back.
     */
    fun save(connection: SftpConnection, password: String? = null) {
        synchronized(LOCK) {
            val stored = readStored()
            check(!stored.unreadable) {
                "The saved servers could not be read, so nothing was overwritten."
            }
            val existing = stored.list.firstOrNull { it.id == connection.id }
            val cleaned = cleaned(connection, existing)
            val identityChanged = existing != null &&
                (cleaned.host.lowercase(Locale.ROOT) != existing.host.lowercase(Locale.ROOT) ||
                    cleaned.port != existing.port || cleaned.user != existing.user)
            val authChanged = existing != null && cleaned.auth != existing.auth

            // Sealed before anything is written: if sealing fails, the stored
            // connection still points where it did, with its own secret.
            val sealedPassword = password
                ?.takeIf { cleaned.auth == SftpAuth.PASSWORD }
                ?.let { box.seal(it, aad(cleaned, PURPOSE_PASSWORD)) }

            val list = stored.list.toMutableList()
            val at = list.indexOfFirst { it.id == cleaned.id }
            if (at >= 0) list[at] = cleaned else list += cleaned
            writeList(list)

            when {
                sealedPassword != null -> secrets.putString(cleaned.id, sealedPassword)
                identityChanged || cleaned.auth == SftpAuth.KEY ->
                    secrets.remove(cleaned.id)
            }
            if (identityChanged ||
                (authChanged && cleaned.auth == SftpAuth.PASSWORD)
            ) {
                // A key kept for one server or user is not carried to
                // another, any more than a password is.
                secrets.remove(KEY_PREFIX + cleaned.id)
                secrets.remove(PASS_PREFIX + cleaned.id)
            }
            forgetChecked(cleaned.id)
        }
    }

    /** The connection as it will be stored: address read, fields trimmed, trust settled. */
    private fun cleaned(
        connection: SftpConnection,
        existing: SftpConnection?,
    ): SftpConnection {
        val address = SftpAddress.parse(connection.host)
            ?: throw IllegalArgumentException("That host cannot be used.")
        val host = address.first
        val port = address.second ?: connection.port
        require(port in 1..65535) { "That port cannot be used." }
        val user = connection.user.trim()
        require(user.isNotEmpty()) { "A user is needed." }
        val addressChanged = existing != null &&
            (host.lowercase(Locale.ROOT) != existing.host.lowercase(Locale.ROOT) ||
                port != existing.port)
        return connection.copy(
            name = connection.name.trim(),
            host = host,
            port = port,
            user = user,
            startPath = connection.startPath.trim(),
            keyLabel = if (connection.auth == SftpAuth.KEY) connection.keyLabel else null,
            keyHasPassphrase =
                connection.auth == SftpAuth.KEY && connection.keyHasPassphrase,
            // A fingerprint carried over from the old address is the old
            // server's; a different one handed in is a deliberate new trust.
            fingerprint = if (addressChanged &&
                connection.fingerprint == existing?.fingerprint
            ) {
                null
            } else {
                connection.fingerprint
            },
        )
    }

    /** Whether a connection has a password kept for it that can actually be opened. */
    fun hasPassword(id: String): Boolean = secretOpens(id, id, PURPOSE_PASSWORD)

    /** Whether a private key is kept for a connection, and can be opened. */
    fun hasKey(id: String): Boolean = secretOpens(id, KEY_PREFIX + id, PURPOSE_KEY)

    /** The key itself, read only when a connection is opened with it. */
    fun keyText(id: String): String? = openSecret(id, KEY_PREFIX + id, PURPOSE_KEY)

    /** Whether the kept key was saved with a passphrase of its own that opens. */
    fun hasKeyPassphrase(id: String): Boolean =
        secretOpens(id, PASS_PREFIX + id, PURPOSE_PASSPHRASE)

    fun keyPassphrase(id: String): String? =
        openSecret(id, PASS_PREFIX + id, PURPOSE_PASSPHRASE)

    /** The password, read at the moment a connection is opened. */
    fun password(id: String): String? = openSecret(id, id, PURPOSE_PASSWORD)

    /**
     * Keeps a private key, sealed the same way a password is, and its passphrase
     * as a second secret. An empty passphrase removes any passphrase kept before:
     * this is called when a key has just been picked, so what is typed beside
     * it is the whole story for that key.
     */
    fun saveKey(id: String, keyText: String, passphrase: String?) {
        synchronized(LOCK) {
            val connection = find(id)
                ?: throw IllegalArgumentException("That server is no longer saved.")
            val sealedKey = box.seal(keyText, aad(connection, PURPOSE_KEY))
            val sealedPassphrase = passphrase?.takeIf { it.isNotEmpty() }
                ?.let { box.seal(it, aad(connection, PURPOSE_PASSPHRASE)) }
            secrets.putString(KEY_PREFIX + id, sealedKey)
            if (sealedPassphrase == null) {
                secrets.remove(PASS_PREFIX + id)
            } else {
                secrets.putString(PASS_PREFIX + id, sealedPassphrase)
            }
            update(id) { it.copy(keyHasPassphrase = sealedPassphrase != null) }
            forgetChecked(id)
        }
    }

    /**
     * Corrects the passphrase of a key already kept, without picking the key
     * file again. An empty passphrase removes the one kept.
     */
    fun saveKeyPassphrase(id: String, passphrase: String?) {
        synchronized(LOCK) {
            val connection = find(id)
                ?: throw IllegalArgumentException("That server is no longer saved.")
            val sealed = passphrase?.takeIf { it.isNotEmpty() }
                ?.let { box.seal(it, aad(connection, PURPOSE_PASSPHRASE)) }
            if (sealed == null) {
                secrets.remove(PASS_PREFIX + id)
            } else {
                secrets.putString(PASS_PREFIX + id, sealed)
            }
            update(id) { it.copy(keyHasPassphrase = sealed != null) }
            forgetChecked(id)
        }
    }

    /** Removes a kept password, leaving the connection itself saved. */
    fun removePassword(id: String) {
        synchronized(LOCK) {
            secrets.remove(id)
            forgetChecked(id)
        }
    }

    /** Removes a kept key and its passphrase, leaving the connection saved. */
    fun removeKey(id: String) {
        synchronized(LOCK) {
            secrets.remove(KEY_PREFIX + id)
            secrets.remove(PASS_PREFIX + id)
            update(id) { it.copy(keyLabel = null, keyHasPassphrase = false) }
            forgetChecked(id)
        }
    }

    /**
     * Remembers the host key this connection first saw.
     *
     * Only a first sighting, or the same key in a newer spelling replacing
     * [replacing], is written. A different key arriving while one is already
     * remembered is refused here as well as at the connection, so two first
     * connections racing cannot quietly overwrite each other's trust.
     * Returns whether [fingerprint] is the one now remembered.
     */
    fun rememberFingerprint(id: String, fingerprint: String, replacing: String?): Boolean {
        synchronized(LOCK) {
            val connection = find(id) ?: return false
            val current = connection.fingerprint
            if (current == fingerprint) return true
            if (!current.isNullOrBlank() && current != replacing) return false
            update(id) { it.copy(fingerprint = fingerprint) }
            return find(id)?.fingerprint == fingerprint
        }
    }

    fun markUsed(id: String, at: Long = System.currentTimeMillis()) {
        synchronized(LOCK) {
            if (find(id) == null) return
            update(id) { it.copy(lastUsedAt = at) }
        }
    }

    /** Deletes a connection, its password and its key. The last one takes the key with it. */
    fun delete(id: String) {
        synchronized(LOCK) {
            val stored = readStored()
            check(!stored.unreadable) {
                "The saved servers could not be read, so nothing was overwritten."
            }
            writeList(stored.list.filterNot { it.id == id })
            secrets.remove(id)
            secrets.remove(KEY_PREFIX + id)
            secrets.remove(PASS_PREFIX + id)
            forgetChecked(id)
            if (secrets.keys().isEmpty()) box.destroy()
        }
    }

    /** Deletes every connection, every password, and the key that sealed them. */
    fun forgetEverything() {
        synchronized(LOCK) {
            connections.remove(KEY_LIST)
            secrets.clear()
            checked.clear()
            box.destroy()
        }
    }

    /** One stored connection, changed in place so the list keeps its order. */
    private fun update(id: String, change: (SftpConnection) -> SftpConnection) {
        val stored = readStored()
        if (stored.unreadable) return
        val list = stored.list.toMutableList()
        val at = list.indexOfFirst { it.id == id }
        if (at < 0) return
        list[at] = change(list[at])
        writeList(list)
    }

    /**
     * Opens one sealed secret for the connection it belongs to. A secret
     * sealed before secrets were bound to their connection is opened the old
     * way once and re-sealed bound, so an update does not cost every saved
     * password; after that, a ciphertext in the wrong slot does not open.
     */
    private fun openSecret(id: String, slot: String, purpose: String): String? {
        synchronized(LOCK) {
            val connection = find(id) ?: return null
            val sealed = secrets.getString(slot) ?: return null
            val bound = aad(connection, purpose)
            box.open(sealed, bound)?.let { return it }
            val legacy = box.open(sealed, "") ?: return null
            runCatching { secrets.putString(slot, box.seal(legacy, bound)) }
            return legacy
        }
    }

    /** What a secret is bound to: this connection, at this address, for this use. */
    private fun aad(connection: SftpConnection, purpose: String): String =
        "sftp:v1:$purpose:${connection.id}:" +
            "${connection.host.lowercase(Locale.ROOT)}:${connection.port}:${connection.user}"

    /**
     * Whether a kept secret can be opened, without handing it out. Existence
     * checks decrypt, and the list screen asks on every redraw; the answer
     * for one sealed value at one address does not change, so it is
     * remembered until the sealed value does.
     */
    private fun secretOpens(id: String, slot: String, purpose: String): Boolean {
        synchronized(LOCK) {
            val connection = find(id) ?: return false
            val sealed = secrets.getString(slot) ?: return false
            val key = "$id|$purpose|${aad(connection, purpose)}"
            checked[key]?.let { (knownSealed, opens) ->
                if (knownSealed == sealed) return opens
            }
            val opens = openSecret(id, slot, purpose) != null
            // Opening may have re-sealed a legacy secret; remember the value
            // now stored, not the one that was read.
            val nowSealed = secrets.getString(slot) ?: sealed
            checked[key] = nowSealed to opens
            return opens
        }
    }

    private val checked = mutableMapOf<String, Pair<String, Boolean>>()

    private fun forgetChecked(id: String) {
        checked.keys.removeAll { it.startsWith("$id|") }
    }

    private fun writeList(list: List<SftpConnection>) {
        val array = JSONArray()
        list.forEach { array.put(encode(it)) }
        connections.putString(KEY_LIST, array.toString())
    }

    private fun encode(connection: SftpConnection): JSONObject = JSONObject().apply {
        put("id", connection.id)
        put("name", connection.name)
        put("host", connection.host)
        put("port", connection.port)
        put("user", connection.user)
        if (connection.startPath.isNotEmpty()) put("startPath", connection.startPath)
        put("auth", connection.auth.name)
        connection.keyLabel?.let { put("keyLabel", it) }
        if (connection.keyHasPassphrase) put("keyHasPassphrase", true)
        connection.fingerprint?.let { put("fingerprint", it) }
        connection.lastUsedAt?.let { put("lastUsedAt", it) }
    }

    /**
     * One stored connection, or null when what is stored cannot be one: no id,
     * no usable address, no user, a port outside the range, or a sign-in
     * method this build does not know - which is never quietly read as
     * password sign-in, because that would send a kept password where a key
     * was meant to go.
     */
    private fun decode(json: JSONObject): SftpConnection? {
        val id = json.optString("id").takeIf { it.isNotEmpty() } ?: return null
        val address = SftpAddress.parse(json.optString("host")) ?: return null
        val port = address.second ?: json.optInt("port", 22)
        if (port !in 1..65535) return null
        val user = json.optString("user").trim().takeIf { it.isNotEmpty() } ?: return null
        val authName = json.optString("auth")
        val auth = when {
            authName.isEmpty() -> SftpAuth.PASSWORD
            else -> runCatching { SftpAuth.valueOf(authName) }.getOrNull() ?: return null
        }
        return SftpConnection(
            id = id,
            name = json.optString("name"),
            host = address.first,
            port = port,
            user = user,
            startPath = json.optString("startPath"),
            auth = auth,
            keyLabel = json.optString("keyLabel").takeIf { it.isNotEmpty() },
            keyHasPassphrase = json.optBoolean("keyHasPassphrase", false),
            fingerprint = json.optString("fingerprint").takeIf { it.isNotEmpty() },
            lastUsedAt = json.optLong("lastUsedAt", 0L).takeIf { it > 0L },
        )
    }

    private companion object {
        const val KEY_LIST = "connections"

        /** Prefixes keep the three kinds of secret apart inside one sealed store. */
        const val KEY_PREFIX = "key:"
        const val PASS_PREFIX = "keypass:"

        const val PURPOSE_PASSWORD = "password"
        const val PURPOSE_KEY = "key"
        const val PURPOSE_PASSPHRASE = "key-passphrase"

        /** One lock for every store in the process, as the list is one list. */
        val LOCK = Any()
    }
}
