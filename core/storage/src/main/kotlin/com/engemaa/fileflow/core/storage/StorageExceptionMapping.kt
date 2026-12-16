package com.engemaa.fileflow.core.storage

/**
 * Turns an exception into the message a person can act on. The UI never shows
 * a raw stack trace or a provider's internal wording.
 */
object StorageErrors {

    fun messageFor(error: Throwable): String = when (error) {
        is StorageException -> when (error.kind) {
            StorageErrorKind.NOT_FOUND -> "That item no longer exists."
            StorageErrorKind.PERMISSION_DENIED ->
                "Catfe does not have permission for that location. Pick the folder again to restore access."
            StorageErrorKind.NOT_SUPPORTED -> "This location does not support that action."
            StorageErrorKind.NAME_CONFLICT -> "An item with that name is already there."
            StorageErrorKind.INVALID_NAME -> "That name cannot be used."
            StorageErrorKind.TIMEOUT -> error.message?.takeIf { it.isNotBlank() }
                ?: "That place did not answer in time. Try again."
            StorageErrorKind.UNKNOWN -> error.message ?: "Something went wrong."
        }
        else -> error.message ?: "Something went wrong."
    }
}
