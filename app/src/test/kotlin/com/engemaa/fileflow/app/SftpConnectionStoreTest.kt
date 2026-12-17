package com.engemaa.fileflow.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.sftp.KeyValueStore
import com.engemaa.fileflow.app.sftp.SecretBox
import com.engemaa.fileflow.app.sftp.SftpConnection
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

    /** A box that is obviously not encryption, so the test can see what is stored. */
    private class ReversingBox : SecretBox {
        var destroyed = 0
        override fun seal(plain: String): String = "sealed:" + plain.reversed()
        override fun open(sealed: String): String? =
            sealed.removePrefix("sealed:").takeIf { sealed.startsWith("sealed:") }?.reversed()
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
        store.rememberFingerprint("c1", "SHA256:abc")
        assertEquals("SHA256:abc", store.find("c1")?.fingerprint)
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
