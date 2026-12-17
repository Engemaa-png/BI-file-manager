package com.engemaa.fileflow.app.sftp

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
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
 */
interface SecretBox {
    fun seal(plain: String): String
    fun open(sealed: String): String?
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

    override fun seal(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        return Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    override fun open(sealed: String): String? = try {
        val parts = sealed.split(":")
        if (parts.size != 2) {
            null
        } else {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }
    } catch (error: Exception) {
        // A key that is gone, a blob from another install, a wiped keystore: all of
        // them mean "cannot open", never "here is something".
        null
    }

    override fun destroy() {
        runCatching { keyStore().deleteEntry(ALIAS) }
    }

    private fun key(): SecretKey {
        val existing = keyStore().getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey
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
        return generator.generateKey()
    }

    private fun keyStore(): KeyStore =
        KeyStore.getInstance(PROVIDER).apply { load(null) }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "catfe-sftp"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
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

/** The real one: a private SharedPreferences file. */
class PreferencesKeyValue(
    private val preferences: android.content.SharedPreferences,
) : KeyValueStore {
    override fun getString(key: String): String? = preferences.getString(key, null)
    override fun putString(key: String, value: String) {
        preferences.edit().putString(key, value).apply()
    }
    override fun remove(key: String) {
        preferences.edit().remove(key).apply()
    }
    override fun clear() {
        preferences.edit().clear().apply()
    }
    override fun keys(): Set<String> = preferences.all.keys
}

/** One saved connection. Never holds the password: that lives sealed, by id. */
/** How a connection signs in. One method at a time, so a failure has one cause. */
enum class SftpAuth { PASSWORD, KEY }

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
 * The saved connections, and their passwords kept apart and sealed.
 *
 * Two files, because they are two different kinds of thing: the connection list is
 * ordinary settings, and the passwords are ciphertext that only the Keystore on
 * this device can open. Deleting a connection deletes its ciphertext; deleting the
 * last one also destroys the key, so nothing sealed survives with nothing left to
 * open it.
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

    fun all(): List<SftpConnection> {
        val stored = connections.getString(KEY_LIST) ?: return emptyList()
        val array = runCatching { JSONArray(stored) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { decode(it) }
        }
    }

    fun find(id: String): SftpConnection? = all().firstOrNull { it.id == id }

    /** Saves a connection; [password] null keeps whatever was there. */
    fun save(connection: SftpConnection, password: String? = null) {
        val others = all().filterNot { it.id == connection.id }
        writeList(others + connection)
        if (!password.isNullOrEmpty()) {
            secrets.putString(connection.id, box.seal(password))
        }
    }

    /** Whether a connection has a password kept for it. Never returns the password. */
    fun hasPassword(id: String): Boolean = secrets.getString(id) != null

    /** Whether a private key is kept for a connection. */
    fun hasKey(id: String): Boolean = secrets.getString(KEY_PREFIX + id) != null

    /** The key itself, read only when a connection is opened with it. */
    fun keyText(id: String): String? {
        val sealed = secrets.getString(KEY_PREFIX + id) ?: return null
        return box.open(sealed)
    }

    /** Whether the kept key was saved with a passphrase of its own. */
    fun hasKeyPassphrase(id: String): Boolean = secrets.getString(PASS_PREFIX + id) != null

    fun keyPassphrase(id: String): String? {
        val sealed = secrets.getString(PASS_PREFIX + id) ?: return null
        return box.open(sealed)
    }

    /**
     * Keeps a private key, sealed the same way a password is, and its passphrase
     * as a second secret. An empty passphrase removes any passphrase kept before.
     */
    fun saveKey(id: String, keyText: String, passphrase: String?) {
        secrets.putString(KEY_PREFIX + id, box.seal(keyText))
        if (passphrase.isNullOrEmpty()) {
            secrets.remove(PASS_PREFIX + id)
        } else {
            secrets.putString(PASS_PREFIX + id, box.seal(passphrase))
        }
    }

    /** The password, read at the moment a connection is opened. */
    fun password(id: String): String? {
        val sealed = secrets.getString(id) ?: return null
        return box.open(sealed)
    }

    /** Remembers the host key this connection first saw. */
    fun rememberFingerprint(id: String, fingerprint: String) {
        val connection = find(id) ?: return
        save(connection.copy(fingerprint = fingerprint))
    }

    fun markUsed(id: String, at: Long = System.currentTimeMillis()) {
        val connection = find(id) ?: return
        save(connection.copy(lastUsedAt = at))
    }

    /** Deletes a connection, its password and its key. The last one takes the key with it. */
    fun delete(id: String) {
        writeList(all().filterNot { it.id == id })
        secrets.remove(id)
        secrets.remove(KEY_PREFIX + id)
        secrets.remove(PASS_PREFIX + id)
        if (secrets.keys().isEmpty()) box.destroy()
    }

    /** Deletes every connection, every password, and the key that sealed them. */
    fun forgetEverything() {
        connections.remove(KEY_LIST)
        secrets.clear()
        box.destroy()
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
        if (connection.startPath.isNotBlank()) put("startPath", connection.startPath)
        put("auth", connection.auth.name)
        connection.keyLabel?.let { put("keyLabel", it) }
        if (connection.keyHasPassphrase) put("keyHasPassphrase", true)
        connection.fingerprint?.let { put("fingerprint", it) }
        connection.lastUsedAt?.let { put("lastUsedAt", it) }
    }

    private fun decode(json: JSONObject): SftpConnection? {
        val id = json.optString("id").takeIf { it.isNotEmpty() } ?: return null
        return SftpConnection(
            id = id,
            name = json.optString("name"),
            host = json.optString("host"),
            port = json.optInt("port", 22),
            user = json.optString("user"),
            startPath = json.optString("startPath"),
            auth = runCatching { SftpAuth.valueOf(json.optString("auth")) }
                .getOrDefault(SftpAuth.PASSWORD),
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
    }
}
