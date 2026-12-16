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
            StorageErrorKind.SIGN_IN_REFUSED ->
                "The server refused the sign-in. Check the user name, the password or the key."
            StorageErrorKind.HOST_KEY_CHANGED ->
                "The server offered a different key than the one saved, so the connection was stopped."
            StorageErrorKind.NO_ANSWER ->
                "The server did not answer. Check the address and the port, and that the phone is online."
            StorageErrorKind.CONNECTION_LOST -> "The connection to the server dropped. Try again."
            StorageErrorKind.UNKNOWN -> error.message ?: "Something went wrong."
        }
        else -> error.message ?: "Something went wrong."
    }
}
