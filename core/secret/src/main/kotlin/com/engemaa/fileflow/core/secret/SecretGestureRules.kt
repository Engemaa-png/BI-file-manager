package com.engemaa.fileflow.core.secret

/**
 * Which gesture opens which folder.
 *
 * Each folder records one way in, and only that one opens it: a scroll to the top must not
 * open a folder he set to open on a double tap, or the gesture would stop being a secret.
 */
object SecretGestureRules {

    /**
     * Whether a gesture made in the folder the hidden one came from should ask for the
     * passphrase.
     *
     * [tappedFile] is the file a double tap landed on, which has to be the one recorded: any
     * file in the folder would make an ordinary double tap open it.
     */
    fun opens(folder: SecretFolder, gesture: SecretGesture, tappedFile: String? = null): Boolean =
        when (folder.gesture) {
            SecretGesture.TOP -> gesture == SecretGesture.TOP
            SecretGesture.BOTTOM -> gesture == SecretGesture.BOTTOM
            SecretGesture.DOUBLE_TAP ->
                gesture == SecretGesture.DOUBLE_TAP &&
                    tappedFile != null &&
                    tappedFile == folder.tapFileName
        }
}
