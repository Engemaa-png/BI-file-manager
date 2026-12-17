package com.engemaa.fileflow.feature.browser.ports

import android.content.Context
import androidx.annotation.StringRes
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.feature.browser.R

/**
 * What a storage failure is called on screen.
 *
 * The data layer hands back what kind of failure it was, and the words live here, in the
 * language that is on. A failure with no better name keeps the message the provider wrote.
 */
object StorageWords {

    /**
     * The sentence for [kind], or [fallback] when this kind has no sentence of its own.
     *
     * The kinds that are about a connection are the ones that used to read as one generic
     * "could not be reached" line: refused sign-in, a changed key, no answer, a dropped
     * connection. Each of those is a different thing to do next, so each says its own.
     */
    fun text(context: Context, kind: StorageErrorKind?, fallback: String?): String? {
        val named = kind?.let { nameFor(it) }
        return when {
            named != null -> context.getString(named)
            else -> fallback
        }
    }

    @StringRes
    fun nameFor(kind: StorageErrorKind): Int? = when (kind) {
        StorageErrorKind.SIGN_IN_REFUSED -> R.string.error_sign_in_refused
        StorageErrorKind.HOST_KEY_CHANGED -> R.string.error_host_key_changed
        StorageErrorKind.NO_ANSWER -> R.string.error_no_answer
        StorageErrorKind.CONNECTION_LOST -> R.string.error_connection_lost
        StorageErrorKind.TIMEOUT -> R.string.error_timeout
        StorageErrorKind.NOT_FOUND -> R.string.error_not_found
        else -> null
    }
}
