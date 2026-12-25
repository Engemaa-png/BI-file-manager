package com.engemaa.fileflow.app.data

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * A .cat file the app was opened to look at, waiting for the editor to pick it up.
 *
 * It is a flow rather than a one-shot value on purpose: the file is read off the main thread, so
 * it arrives after the screen has already composed, and a screen that looked once would find
 * nothing and show an empty editor - which is exactly what "the app opens but does not read the
 * file" looked like. The screen watches instead, and clears what it took.
 */
object PendingScript {

    private val pending = MutableStateFlow<String?>(null)

    /** Whether a file was handed over but could not be read, so the screen can say so. */
    private val unreadable = MutableStateFlow(false)

    val text: MutableStateFlow<String?> get() = pending
    val problem: MutableStateFlow<Boolean> get() = unreadable

    fun offer(script: String) {
        unreadable.value = false
        pending.value = script
    }

    /** The file arrived but its content did not, which is worth saying rather than showing nothing. */
    fun failed() {
        pending.value = null
        unreadable.value = true
    }

    fun clear() {
        pending.value = null
        unreadable.value = false
    }
}
