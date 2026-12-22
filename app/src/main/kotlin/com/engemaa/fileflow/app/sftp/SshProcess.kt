package com.engemaa.fileflow.app.sftp

import android.content.Context
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import java.io.File

/**
 * The home directory the SSH library expects, which Android does not have.
 *
 * Apache MINA SSHD reads the JVM's `user.home` while its own classes are being set up: the
 * default keys folder, the client configuration file at `~/.ssh/config` and the known-hosts
 * file all hang off it. Android has no such property, so the first class that touches it
 * throws "No user home" - and because that happens in a static initializer, the class stays
 * broken for the rest of the process, however many times it is caught.
 *
 * So the property is pointed at the app's own files directory before anything from the
 * library is loaded, from the one place that runs before every screen: the application. The
 * folder is made here too, so a path under it is a real path rather than one the library has
 * to invent. [ensurePrepared] is the check every SSH call makes, so a missed preparation is
 * a sentence on the screen instead of a crash at the moment he opens a server.
 */
object SshProcess {

    /** Where the library thinks home is: the app's own files directory, never the phone's. */
    private const val HOME_FOLDER = "ssh-home"

    @Volatile
    private var prepared = false

    /** Whether the property has been set in this process. */
    val isPrepared: Boolean get() = prepared

    /**
     * Points `user.home` at the app's own folder, once.
     *
     * Idempotent on purpose: the application calls it at start, and a test or a second
     * entry point may call it again. Setting it twice would be harmless, but doing it once
     * keeps the folder and the property from being able to disagree.
     */
    fun prepare(context: Context) {
        if (prepared) return
        synchronized(this) {
            if (prepared) return
            val home = File(context.applicationContext.filesDir, HOME_FOLDER)
            runCatching { home.mkdirs() }
            // The two properties the library reads before it reads anything else. The temp
            // folder goes with them: a library that cannot write where it expects writes
            // nowhere, and Android's own temp is per-process and private.
            System.setProperty("user.home", home.absolutePath)
            System.setProperty("java.io.tmpdir", context.applicationContext.cacheDir.absolutePath)
            prepared = true
        }
    }

    /**
     * The check before an SSH call, with a last-resort home of its own.
     *
     * The application always prepares properly first, so this normally does nothing. It is
     * here for the process that did not go through the application - a test, or a future
     * entry point - because a home in the temporary folder is harmless and a class whose
     * static initializer has already failed cannot be repaired in that process at all. What
     * it must never do is let the library load with no home and poison itself.
     */
    fun ensurePrepared() {
        if (prepared) return
        synchronized(this) {
            if (prepared) return
            val fallback = File(System.getProperty("java.io.tmpdir") ?: ".", HOME_FOLDER)
            runCatching { fallback.mkdirs() }
            System.setProperty("user.home", fallback.absolutePath)
            prepared = true
        }
    }
}
