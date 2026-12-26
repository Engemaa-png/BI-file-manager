package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.core.storage.HostKeyChangedException
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.feature.browser.ports.ErrorWords

/**
 * What the app says when something fails, in the language he is reading.
 *
 * The kinds are named in the core; the words are here, where the resources are. Every
 * failure the browser shows comes through this, so a refused password or an unreachable
 * server reads in Arabic or German like the rest of the app instead of falling back to an
 * English sentence written in a module that has no language.
 */
class StorageErrorWords(private val context: Context) : ErrorWords {

    override fun forError(error: Throwable): String {
        if (error is HostKeyChangedException) {
            return forHostKeyChange(error.remembered, error.current)
        }
        return forKind((error as? StorageException)?.kind)
    }

    /**
     * The sentence for a kind, for a caller that kept the kind rather than the exception -
     * a login test keeps what the server said so the row can be written in the language that
     * is on, long after the exception is gone.
     */
    fun forKind(kind: StorageErrorKind?): String = when (kind) {
        StorageErrorKind.NOT_FOUND -> say(R.string.error_not_found)
        StorageErrorKind.PERMISSION_DENIED -> say(R.string.error_permission_denied)
        StorageErrorKind.NOT_SUPPORTED -> say(R.string.error_not_supported)
        StorageErrorKind.NAME_CONFLICT -> say(R.string.error_name_conflict)
        StorageErrorKind.INVALID_NAME -> say(R.string.error_invalid_name)
        StorageErrorKind.TIMEOUT -> say(R.string.error_timeout)
        StorageErrorKind.SIGN_IN_REFUSED -> say(R.string.error_sign_in_refused)
        StorageErrorKind.HOST_KEY_CHANGED -> say(R.string.error_host_key_changed)
        StorageErrorKind.NO_ANSWER -> say(R.string.error_no_answer)
        StorageErrorKind.CONNECTION_LOST -> say(R.string.error_connection_lost)
        StorageErrorKind.UNKNOWN, null -> say(R.string.error_unknown)
    }

    override fun forHostKeyChange(remembered: String, current: String): String =
        context.getString(R.string.error_host_key_changed_detail, remembered, current)

    /** An archive failure, in the words the archive screens already use. */
    override fun forArchive(
        problem: com.engemaa.fileflow.core.archive.ArchiveProblem,
        limit: Long?,
    ): String = com.engemaa.fileflow.feature.browser.ArchiveWords.problem(context, problem, limit)

    private fun say(id: Int): String = context.getString(id)
}
