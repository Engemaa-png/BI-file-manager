package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.secret.SecretFile
import com.engemaa.fileflow.core.secret.SecretFolder
import com.engemaa.fileflow.core.secret.SecretGesture
import java.io.InputStream

/**
 * The browser knows a folder can be hidden but not where the app keeps it.
 *
 * The app owns the storage and the passphrase hashing; the browser owns the folder on
 * screen. A hide hands over the bytes, and a reveal asks for them back so they can be
 * written where they came from.
 */
interface SecretBridge {

    /** Everything he has hidden, newest first. */
    fun folders(): List<SecretFolder>

    /** The hidden folder that used to be at [path], for a gesture made in that folder. */
    fun atPath(path: String): SecretFolder?

    /**
     * The hidden child of the folder at [parentPath] that answers to [gesture].
     *
     * A gesture is made where the folder used to live, which is the parent: the hidden
     * folder itself is gone from the device and cannot be gestured in. Each child records
     * the gesture that opens it, so one parent holds one child on a scroll to the top, one
     * on a scroll to the bottom, and the rest on a file in the parent he names.
     */
    fun atParent(
        parentPath: String,
        gesture: SecretGesture,
        tappedFile: String? = null,
    ): SecretFolder?

    /**
     * Hides one folder.
     *
     * [files] is what it holds, by path inside it, and [open] hands back each one's bytes.
     * Null means it was not made: the phrase was too short, or there was nothing to hide.
     */
    suspend fun hide(
        name: String,
        originalPath: String,
        originalName: String,
        passphrase: String,
        gesture: SecretGesture,
        tapFileName: String?,
        files: List<SecretFile>,
        open: (SecretFile) -> InputStream,
    ): SecretFolder?

    /** Whether [passphrase] opens the folder. */
    fun opens(id: String, passphrase: String): Boolean

    fun contents(id: String): List<SecretFile>

    /**
     * Writes the files he picked back where the folder came from, and says how many went
     * back. What he did not pick stays hidden.
     */
    suspend fun restore(id: String, paths: List<String>): Int

    /** Writes every file back where the folder came from, and says how many went back. */
    suspend fun reveal(id: String): Int

    /** Forgets a hidden folder and what it holds. */
    fun forget(id: String): Boolean
}
