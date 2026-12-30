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

    /**
     * The name of a file that was claimed and is still being read.
     *
     * Set the moment the intent is taken, before a byte is read, so the screen can open the
     * editor at once and say it is reading. Waiting for the read instead is what he saw: the
     * app showed its ordinary screen first and the editor only appeared once the file had
     * been read, which reads as "it did not open".
     */
    private val claimed = MutableStateFlow<String?>(null)

    val text: MutableStateFlow<String?> get() = pending
    val problem: MutableStateFlow<Boolean> get() = unreadable

    /** The file being read right now, or null when nothing is in flight. */
    val reading: MutableStateFlow<String?> get() = claimed

    /** A .cat file was taken from another app; the read has not finished yet. */
    fun claim(name: String?) {
        unreadable.value = false
        pending.value = null
        claimed.value = name ?: ""
    }

    fun offer(script: String) {
        unreadable.value = false
        claimed.value = null
        pending.value = script
    }

    /** The file arrived but its content did not, which is worth saying rather than showing nothing. */
    fun failed() {
        pending.value = null
        claimed.value = null
        unreadable.value = true
    }

    fun clear() {
        pending.value = null
        unreadable.value = false
        claimed.value = null
    }
}
