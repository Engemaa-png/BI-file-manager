package com.engemaa.fileflow.app.sftp

import org.junit.Assert.assertEquals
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
}
