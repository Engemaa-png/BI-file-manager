package com.engemaa.fileflow.app.data

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * A .cat file the app was opened to look at, waiting for the editor to pick it up.
 *
 * A script opened from another app arrives before the automations screen exists, and the
 * activity cannot compose a tab. So the text waits here for one moment: the editor reads it,
 * puts it in the field with its errors showing, and clears it. It is a plain object rather
 * than a file on disk because it is one hand-over inside one launch, not a queue.
 */
object PendingScript {

    private val pending = MutableStateFlow<String?>(null)

    /** What is waiting, if anything, as a flow the editor can watch. */
    val text: MutableStateFlow<String?> get() = pending

    fun offer(script: String) {
        pending.value = script
    }

    /** Takes what is waiting, so it is opened once and not on every recomposition. */
    fun take(): String? {
        val script = pending.value
        pending.value = null
        return script
    }
}
