package com.engemaa.fileflow.app.sftp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Where a browser id sits on a server.
 *
 * The browser's root is the account's home: that is where every other SFTP client opens, and
 * a server can refuse - or answer empty - for a "/" the account cannot list. So the app's own
 * "/" has to mean the home, and everything under it has to stay relative to it.
 */
class SftpHomeTest {

    @Test
    fun `the app's root is the account's home`() {
        assertEquals("/home/ahmed", SftpHome.serverPath("/home/ahmed", "/"))
    }

    @Test
    fun `a folder under the root sits under the home`() {
        assertEquals("/home/ahmed/Documents", SftpHome.serverPath("/home/ahmed", "/Documents"))
        assertEquals("/home/ahmed/Documents/notes.txt", SftpHome.serverPath("/home/ahmed", "/Documents/notes.txt"))
    }

    @Test
    fun `a server whose home is the root itself is unchanged`() {
        assertEquals("/", SftpHome.serverPath("/", "/"))
        assertEquals("/Documents", SftpHome.serverPath("/", "/Documents"))
    }

    @Test
    fun `a home with a trailing slash is still one folder`() {
        assertEquals("/home/ahmed", SftpHome.serverPath("/home/ahmed/", "/"))
        assertEquals("/home/ahmed/x", SftpHome.serverPath("/home/ahmed/", "/x"))
    }

    // The saved start folder is a path as the server writes it, and the browser works in ids
    // relative to the home. Reading one as the other put the home in front of an absolute
    // path, which is a folder that does not exist, so the browser fell back to the top.

    @Test
    fun `an absolute server path under the home becomes its id`() {
        assertEquals("/files", SftpHome.browserId("/home/ahmed", "/home/ahmed/files"))
        assertEquals("/files/tax", SftpHome.browserId("/home/ahmed", "/home/ahmed/files/tax"))
    }

    @Test
    fun `the home itself is the app's root`() {
        assertEquals("/", SftpHome.browserId("/home/ahmed", "/home/ahmed"))
        assertEquals("/", SftpHome.browserId("/home/ahmed", ""))
        assertEquals("/", SftpHome.browserId("/home/ahmed", "   "))
    }

    @Test
    fun `a trailing slash does not make a different folder`() {
        assertEquals("/files", SftpHome.browserId("/home/ahmed", "/home/ahmed/files/"))
        assertEquals("/files", SftpHome.browserId("/home/ahmed", "/home/ahmed//files//"))
        assertEquals("/", SftpHome.browserId("/home/ahmed", "/home/ahmed/"))
    }

    @Test
    fun `a path written from the home is read from the home`() {
        assertEquals("/files", SftpHome.browserId("/home/ahmed", "files"))
        assertEquals("/files/tax", SftpHome.browserId("/home/ahmed", "files/tax"))
        assertEquals("/files", SftpHome.browserId("/home/ahmed", "./files"))
    }

    @Test
    fun `a path above the home has no id, because up from the top stays there`() {
        assertNull(SftpHome.browserId("/home/ahmed", "/home"))
        assertNull(SftpHome.browserId("/home/ahmed", "/etc"))
        assertNull(SftpHome.browserId("/home/ahmed", "../other"))
        assertNull(SftpHome.browserId("/home/ahmed", "/home/ahmed/../other"))
    }

    @Test
    fun `dots inside the home settle before the id is built`() {
        assertEquals("/files", SftpHome.browserId("/home/ahmed", "/home/ahmed/tax/../files"))
        assertEquals("/", SftpHome.browserId("/home/ahmed", "files/.."))
    }

    @Test
    fun `a server whose home is the root keeps its own paths as ids`() {
        assertEquals("/data", SftpHome.browserId("/", "/data"))
        assertEquals("/", SftpHome.browserId("/", "/"))
        assertEquals("/", SftpHome.browserId("/", ""))
    }

    @Test
    fun `a tilde means the home, as a person writes it`() {
        assertEquals("/", SftpHome.browserId("/home/ahmed", "~"))
        assertEquals("/files", SftpHome.browserId("/home/ahmed", "~/files"))
    }

    @Test
    fun `an id can never address anything above the home`() {
        assertEquals("/home/ahmed/etc", SftpHome.serverPath("/home/ahmed", "/../../etc"))
        assertEquals("/home/ahmed", SftpHome.serverPath("/home/ahmed", "/.."))
    }

    @Test
    fun `a server name with spaces or a backslash survives the round trip`() {
        assertEquals(
            "/home/ahmed/ notes.txt ",
            SftpHome.serverPath("/home/ahmed", "/ notes.txt "),
        )
        assertEquals(
            "/home/ahmed/b\\c.txt",
            SftpHome.serverPath("/home/ahmed", "/b\\c.txt"),
        )
    }
}
