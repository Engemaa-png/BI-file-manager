package com.engemaa.fileflow.app.automation

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The stop switch, and the one place runs are let through.
 *
 * Automation that cannot be stopped is not automation a person can trust with a
 * delete. Two things live here:
 *
 * - [AutomationPauseStore] keeps the switch itself. While it is on, nothing runs:
 *   not a rule he presses, not the folder watch, not the periodic check. The
 *   switch is kept in the app's own preferences so it survives the app being
 *   closed, because a pause that a restart clears is not a pause.
 * - [AutomationQueue] is one gate that every run goes through, so two rules never
 *   act on the same files at the same moment. The second run waits for the first
 *   instead of running beside it.
 */
internal class AutomationPauseStore(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences("automation-pause", Context.MODE_PRIVATE)

    fun paused(): Boolean = preferences.getBoolean(KEY_PAUSED, false)

    fun setPaused(paused: Boolean) {
        preferences.edit().putBoolean(KEY_PAUSED, paused).apply()
    }

    private companion object {
        const val KEY_PAUSED = "paused"
    }
}

/** What is running and what is waiting for it, for the screen to say out loud. */
internal data class QueueState(
    val running: String? = null,
    val waiting: List<String> = emptyList(),
) {
    val busy: Boolean get() = running != null || waiting.isNotEmpty()
}

internal object AutomationQueue {

    /** One run at a time, whichever rule asked and however it was triggered. */
    private val gate = Mutex()

    private val _state = MutableStateFlow(QueueState())

    /**
     * What the queue is doing now.
     *
     * A run that waits is not a run that vanished: the screen shows the name of the
     * rule holding the gate and the names of the ones behind it, so a rule that
     * seems not to have run can be seen waiting instead of being guessed at.
     */
    val state: StateFlow<QueueState> = _state.asStateFlow()

    suspend fun <T> run(name: String, block: suspend () -> T): T {
        _state.update { it.copy(waiting = it.waiting + name) }
        try {
            return gate.withLock {
                _state.update { it.copy(running = name, waiting = it.waiting - name) }
                try {
                    block()
                } finally {
                    _state.update { it.copy(running = null) }
                }
            }
        } finally {
            _state.update { it.copy(waiting = it.waiting - name) }
        }
    }
}
