package com.engemaa.fileflow.core.archive

/**
 * What an archive that wants a password says.
 *
 * Two different things, said differently, because they call for different actions: one is
 * "this needs a password, ask him for it", the other is "that password did not work, say so
 * and let him try again". Reporting either as a damaged file would send him looking for the
 * wrong problem.
 */
object ArchivePassword {

    const val NEEDS = "This archive needs a password."
    const val WRONG = "That password does not open this archive."

    /**
     * Whether a failure looks like "this is encrypted" rather than "this is broken".
     *
     * The archive library does not name the case, so this reads its message: an encrypted
     * 7z reports a missing or wrong password, a damaged one reports a header or CRC error.
     */
    fun looksEncrypted(error: Throwable): Boolean {
        val text = (error.message.orEmpty() + " " + (error.cause?.message.orEmpty())).lowercase()
        return "password" in text || "encrypt" in text
    }
}
