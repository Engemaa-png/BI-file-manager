package com.engemaa.fileflow.app

import android.app.Application
import com.engemaa.fileflow.app.screens.CrashLog
import com.engemaa.fileflow.app.sftp.SshProcess

/**
 * The process itself, which exists only to keep a record of a crash.
 *
 * It is registered here rather than in an activity because the crashes worth recording happen
 * before any screen: the app is opened, dies, and the person is left with nothing to say about
 * it. Nothing else belongs in here - a slow or fragile onCreate delays every launch.
 */
class CatfeApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // Before anything else, and before any SSH class can be loaded: the library reads
        // the JVM's home directory while it sets itself up, Android has none, and the
        // failure happens in a static initializer, so it cannot be repaired later in the
        // process. This is the only place early enough to be sure.
        runCatching { SshProcess.prepare(this) }
        runCatching { CrashLog.install(this) }
    }
}
