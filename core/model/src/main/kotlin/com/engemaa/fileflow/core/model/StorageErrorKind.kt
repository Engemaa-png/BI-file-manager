package com.engemaa.fileflow.core.model

/**
 * What kind of failure a storage call hit.
 *
 * It lives here, in the model, rather than with the storage interfaces, because a report of a
 * batch says why one item failed and that report is model too: a batch that can only say "one
 * file failed" is the line he will ask about next.
 */
enum class StorageErrorKind {
    NOT_FOUND,
    PERMISSION_DENIED,
    NOT_SUPPORTED,
    NAME_CONFLICT,
    INVALID_NAME,

    /** The place did not answer in the time the app was willing to wait. */
    TIMEOUT,

    /** The server refused the sign-in: the user name, the password or the key. */
    SIGN_IN_REFUSED,

    /** The server offered a different key than the one saved, so the connection was stopped. */
    HOST_KEY_CHANGED,

    /** Nothing answered at that address and port. */
    NO_ANSWER,

    /** The connection opened and then went away. */
    CONNECTION_LOST,
    UNKNOWN,
}
