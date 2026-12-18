package com.engemaa.fileflow.feature.browser

/**
 * A hidden folder he has opened, as it stands on screen.
 *
 * The files are the app's own bytes: nothing here is on the device's shared storage, and
 * opening this does not put anything back. What he sees is read from inside the app, which
 * is the only place the files exist while they are hidden.
 */
data class SecretOpen(
    val id: String,
    /** What he called the folder when he hid it. */
    val name: String,
    /** Where he is inside it, relative to its top: empty at the top. */
    val path: String = "",
    /** What the folder at [path] holds, folders first. */
    val entries: List<SecretEntry> = emptyList(),
    /** How many files the last put-back moved, so the screen can say what happened. */
    val lastPutBack: Int? = null,
)

/** One row inside a hidden folder. */
data class SecretEntry(
    /** The path relative to the folder's top. */
    val path: String,
    val name: String,
    val isFolder: Boolean,
    /** A file's size, or everything a folder holds. */
    val size: Long = 0L,
)
