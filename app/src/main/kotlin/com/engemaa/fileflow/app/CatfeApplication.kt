package com.engemaa.fileflow.app

import android.app.Application
import com.engemaa.fileflow.app.screens.CrashLog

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
        runCatching { CrashLog.install(this) }
    }
}
