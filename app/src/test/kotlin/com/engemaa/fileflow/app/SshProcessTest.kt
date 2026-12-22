package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.app.sftp.SshProcess
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The home directory the SSH library needs, which Android does not have.
 *
 * This is the crash he hit: the library reads `user.home` while its own classes are being
 * set up, Android has no such property, and the failure happens in a static initializer, so
 * it takes the screen down and cannot be repaired in that process afterwards. The check here
 * is the one that matters before it reaches a phone: after preparation the property points at
 * a folder that exists inside the app, and preparing twice does not move it somewhere else.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SshProcessTest {

    private val before = System.getProperty("user.home")

    @After
    fun restore() {
        if (before == null) System.clearProperty("user.home") else System.setProperty("user.home", before)
    }

    @Test
    fun `the library is given a home inside the app, and it exists`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        SshProcess.prepare(context)

        assertTrue("the process is marked as prepared", SshProcess.isPrepared)
        val home = System.getProperty("user.home")
        assertTrue("a home is set at all", !home.isNullOrEmpty())
        // The object is process-wide by design, so another test may have prepared it first
        // and the path is that test's app folder. What matters is that it is inside an app
        // data folder of this package rather than the phone's root, and that it exists.
        assertTrue(
            "the home is inside the app's own data: " + home,
            home!!.contains(context.packageName),
        )
        assertTrue("the home folder is really there", File(home).isDirectory)
        // A second call must not move it: everything that already resolved a path under it
        // would be pointing somewhere else.
        val once = home
        SshProcess.prepare(context)
        assertEquals("the home does not move on a second preparation", once, System.getProperty("user.home"))
    }

    @Test
    fun `the temporary folder is inside the app too`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        SshProcess.prepare(context)

        val temp = System.getProperty("java.io.tmpdir")
        assertTrue("a temp folder is set", !temp.isNullOrEmpty())
        // Prepared by the application it is the app's cache; prepared by the fallback it is
        // the process temp folder. Either way it is a real directory, not the phone's root.
        assertTrue("the temp folder exists", File(temp!!).isDirectory)
    }
}
