package com.engemaa.fileflow.core.archive

import java.io.InputStream
import net.lingala.zip4j.io.inputstream.ZipInputStream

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
    /**
     * Whether an archive wants a password, read from its own headers before anything is
     * taken out of it.
     *
     * He asked for the recognition, not the failure: asking for the password up front is
     * one question, and failing first and then asking is two, with a message in between
     * that says the archive could not be opened when all it needed was the password. A
     * protected ZIP says so in each entry's header, so the headers are read and nothing
     * else. A 7z keeps that in its header block, which the reader reports as "needs a
     * password" on opening, so it is left to the reader rather than guessed at here.
     */
    fun needsPassword(input: InputStream, type: ArchiveType): Boolean = when (type) {
        // Neither of these can carry a password: 7z keeps its own kind, and tar has none.
        ArchiveType.SEVEN_Z, ArchiveType.TAR -> false
        ArchiveType.ZIP -> try {
            // The first entry's own header is enough and costs one read: an archive this
            // app made is encrypted all the way through, and a mixed one still ends in the
            // reader's own "needs a password" when it reaches the protected entry.
            ZipInputStream(input).use { zip -> zip.nextEntry?.isEncrypted == true }
        } catch (error: Exception) {
            // A reader that refuses the entry without a password is telling us the same
            // thing as the flag would, so its own words are the answer.
            looksEncrypted(error)
        }
    }

    fun looksEncrypted(error: Throwable): Boolean {
        val text = (error.message.orEmpty() + " " + (error.cause?.message.orEmpty())).lowercase()
        return "password" in text || "encrypt" in text
    }
}
