package com.engemaa.fileflow.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.sftp.KeyValueStore
import com.engemaa.fileflow.app.sftp.SecretBox
import com.engemaa.fileflow.app.sftp.SftpConnection
import com.engemaa.fileflow.app.sftp.SftpAddress
import com.engemaa.fileflow.app.sftp.SftpAuth
import com.engemaa.fileflow.app.sftp.SftpConnectionStore

class SftpConnectionStoreTest {

    private class MapStore : KeyValueStore {
        val values = mutableMapOf<String, String>()
        override fun getString(key: String): String? = values[key]
        override fun putString(key: String, value: String) {
            values[key] = value
        }
        override fun remove(key: String) {
            values.remove(key)
        }
        override fun clear() {
            values.clear()
        }
        override fun keys(): Set<String> = values.keys.toSet()
    }

    /**
     * A box that is obviously not encryption, so the test can see what is stored.
     * It does bind the additional data in, the way the real box does, so a
     * secret sealed for one server does not open for another.
     */
    private class ReversingBox : SecretBox {
        var destroyed = 0
        override fun seal(plain: String, aad: String): String =
            "sealed:" + aad.hashCode() + ":" + plain.reversed()
        override fun open(sealed: String, aad: String): String? {
            val prefix = "sealed:" + aad.hashCode() + ":"
            return sealed.removePrefix(prefix).takeIf { sealed.startsWith(prefix) }?.reversed()
        }
        override fun destroy() {
            destroyed++
        }
    }

    private val list = MapStore()
    private val secrets = MapStore()
    private val box = ReversingBox()
    private val store = SftpConnectionStore(list, secrets, box)

    private fun connection(id: String = "c1", name: String = "Home server") = SftpConnection(
        id = id,
        name = name,
        host = "example.test",
        port = 2222,
        user = "ahmed",
    )

    @Test
    fun `a saved connection comes back without its password`() {
        store.save(connection(), password = "hunter2")
        val saved = store.all().single()
        assertEquals("example.test", saved.host)
        assertEquals(2222, saved.port)
        assertEquals("ahmed", saved.user)
        assertFalse(saved.toString().contains("hunter2"))
    }

    @Test
    fun `the password is stored sealed, never in the clear`() {
        store.save(connection(), password = "hunter2")
        val stored = secrets.values.getValue("c1")
        assertFalse(stored.contains("hunter2"))
        assertEquals("hunter2", store.password("c1"))
    }

    @Test
    fun `saving without a password keeps the one that was there`() {
        store.save(connection(), password = "hunter2")
        store.save(connection(name = "Renamed"))
        assertEquals("hunter2", store.password("c1"))
        assertEquals("Renamed", store.all().single().name)
    }

    @Test
    fun `hasPassword says whether one is kept, without returning it`() {
        assertFalse(store.hasPassword("c1"))
        store.save(connection(), password = "hunter2")
        assertTrue(store.hasPassword("c1"))
    }

    @Test
    fun `deleting a connection deletes its password`() {
        store.save(connection(), password = "hunter2")
        store.delete("c1")
        assertTrue(store.all().isEmpty())
        assertNull(store.password("c1"))
        assertEquals(1, box.destroyed)
    }

    @Test
    fun `deleting one of two connections keeps the key`() {
        store.save(connection("c1"), password = "one")
        store.save(connection("c2", name = "Second"), password = "two")
        store.delete("c1")
        assertEquals(0, box.destroyed)
        assertEquals("two", store.password("c2"))
    }

    @Test
    fun `forgetting everything clears the list, the passwords and the key`() {
        store.save(connection("c1"), password = "one")
        store.save(connection("c2", name = "Second"), password = "two")
        store.forgetEverything()
        assertTrue(store.all().isEmpty())
        assertTrue(secrets.values.isEmpty())
        assertEquals(1, box.destroyed)
    }

    @Test
    fun `a fingerprint is remembered on the connection`() {
        store.save(connection())
        assertTrue(store.rememberFingerprint("c1", "SHA256:abc", replacing = null))
        assertEquals("SHA256:abc", store.find("c1")?.fingerprint)
    }

    @Test
    fun `a remembered fingerprint is never silently overwritten`() {
        store.save(connection())
        store.rememberFingerprint("c1", "SHA256:abc", replacing = null)
        // A second first-connection racing the first must not replace the pin.
        assertTrue(!store.rememberFingerprint("c1", "SHA256:evil", replacing = null))
        assertEquals("SHA256:abc", store.find("c1")?.fingerprint)
        // Replacing the exact old spelling is the deliberate migration path.
        assertTrue(store.rememberFingerprint("c1", "SHA256:def", replacing = "SHA256:abc"))
        assertEquals("SHA256:def", store.find("c1")?.fingerprint)
    }

    @Test
    fun `using and editing a server does not move it in the list`() {
        store.save(connection("c1"), password = "one")
        store.save(connection("c2", name = "Second"), password = "two")
        store.markUsed("c1", at = 99L)
        store.rememberFingerprint("c1", "SHA256:abc", replacing = null)
        store.save(connection("c1", name = "Renamed"))
        assertEquals(listOf("c1", "c2"), store.all().map { it.id })
    }

    @Test
    fun `pointing a connection at another server drops its secret and host key`() {
        store.save(
            connection().copy(fingerprint = "SHA256:abc"),
            password = "hunter2",
        )
        store.save(connection().copy(host = "other.test", fingerprint = "SHA256:abc"))
        assertNull(store.find("c1")?.fingerprint)
        assertNull(store.password("c1"))
        assertFalse(store.hasPassword("c1"))
    }

    @Test
    fun `changing the user drops the kept password too`() {
        store.save(connection(), password = "hunter2")
        store.save(connection().copy(user = "someone-else"))
        assertNull(store.password("c1"))
    }

    @Test
    fun `switching how it signs in deletes the other secret`() {
        store.save(connection(), password = "hunter2")
        store.save(connection().copy(auth = SftpAuth.KEY))
        assertNull(store.password("c1"))
        store.saveKey("c1", "key-text", "phrase")
        assertEquals("key-text", store.keyText("c1"))
        store.save(connection().copy(auth = SftpAuth.PASSWORD))
        assertNull(store.keyText("c1"))
        assertNull(store.keyPassphrase("c1"))
    }

    @Test
    fun `an empty password is a password, and can be kept`() {
        store.save(connection(), password = "")
        assertTrue(store.hasPassword("c1"))
        assertEquals("", store.password("c1"))
    }

    @Test
    fun `a kept key's passphrase can be corrected without the key file`() {
        store.save(connection().copy(auth = SftpAuth.KEY))
        store.saveKey("c1", "key-text", "wrong")
        store.saveKeyPassphrase("c1", "right")
        assertEquals("key-text", store.keyText("c1"))
        assertEquals("right", store.keyPassphrase("c1"))
        assertTrue(store.find("c1")?.keyHasPassphrase == true)
    }

    @Test
    fun `a pasted address is read as the host and port it means`() {
        store.save(connection().copy(host = "sftp://ahmed@example.test:2222/files"))
        val saved = store.find("c1")!!
        assertEquals("example.test", saved.host)
        assertEquals(2222, saved.port)
        assertEquals("example.test" to 2222, SftpAddress.parse("example.test:2222"))
        assertEquals("::1" to 22, SftpAddress.parse("[::1]:22"))
        assertNull(SftpAddress.parse("example.test:ssh"))
        assertNull(SftpAddress.parse("not a host"))
        assertNull(SftpAddress.parse(""))
    }

    @Test
    fun `an unreadable saved list is never overwritten`() {
        list.putString("connections", "this is not json")
        assertTrue(store.all().isEmpty())
        assertTrue(runCatching { store.save(connection()) }.isFailure)
        assertEquals("this is not json", list.values["connections"])
    }

    @Test
    fun `a secret that cannot be opened does not count as kept`() {
        store.save(connection())
        secrets.putString("c1", "sealed-for-someone-else")
        assertFalse(store.hasPassword("c1"))
    }

    @Test
    fun `marking a connection used keeps its password`() {
        store.save(connection(), password = "hunter2")
        store.markUsed("c1", at = 1234L)
        assertEquals(1234L, store.find("c1")?.lastUsedAt)
        assertEquals("hunter2", store.password("c1"))
    }

    @Test
    fun `a secret that cannot be opened reads as no password`() {
        secrets.putString("c1", "not a sealed value")
        assertNull(store.password("c1"))
    }
}
