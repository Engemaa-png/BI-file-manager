package com.engemaa.fileflow.core.secret

/**
 * A folder he hid.
 *
 * What it is: the folder's files live in the app's own storage now, and the folder at the
 * path it came from is gone, so no other app and not the system can see them. What it is
 * not: encrypted. The files are as readable as the app's own data, so this is called a
 * secret folder and never a secure one, and the screen says so where he makes one.
 */
data class SecretFolder(
    val id: String,
    /** What he calls it inside the app. */
    val name: String,
    /** Where it lived before it was hidden, which is where revealing puts it back. */
    val originalPath: String,
    /** The name of the folder at that path, which revealing gives it again. */
    val originalName: String,
    /** A salted hash of the passphrase: the phrase itself is never stored. */
    val passphraseHash: String,
    val salt: String,
    val gesture: SecretGesture,
    /** The file a double tap has to land on, when that is the gesture. */
    val tapFileName: String? = null,
    val files: Int = 0,
    val bytes: Long = 0L,
    val hiddenAt: Long = 0L,
)

/** How he opens a secret folder from the folder it used to be in. */
enum class SecretGesture {
    /** Scrolling the list to its very top. */
    TOP,

    /** Scrolling the list to its very bottom. */
    BOTTOM,

    /** Double-tapping one particular file. */
    DOUBLE_TAP,
}

/** One file inside a hidden folder, by its path relative to the folder's top. */
data class SecretFile(
    val path: String,
    val size: Long,
)
