package com.engemaa.fileflow.core.model

import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.ByteBuffer
import java.nio.charset.Charset

/**
 * What a file's bytes are, as far as comparing two of them is concerned.
 *
 * Reading bytes as UTF-8 whatever they are is how a comparison ends up showing nonsense and
 * calling it a difference: a Windows-1256 file and a UTF-16 file both decode into something,
 * and that something is not the text the person wrote. Refusing with a reason is the honest
 * answer, so this decides rather than guesses.
 */
object TextBytes {

    /** What the bytes turned out to be. */
    sealed interface Decoded {
        /** Text, with a byte order mark taken off if it had one. */
        data class Text(val text: String) : Decoded

        /** Not text this app can compare, and why, in words for the screen. */
        data class Refused(val reason: Refusal) : Decoded
    }

    enum class Refusal {
        /** The bytes are not valid UTF-8. */
        NOT_UTF8,

        /** The bytes start with a UTF-16 or UTF-32 byte order mark. */
        UTF16,

        /** The bytes hold zero bytes where text would not, which is how binary looks. */
        BINARY,
    }

    private const val BOM_UTF8 = '\uFEFF'

    /**
     * Whether these bytes are text at all, without saying which encoding they are in.
     *
     * This is the editor's question, not the comparison's. Comparing two files has to know
     * that both are the same encoding, so [decode] refuses anything that is not UTF-8. A file
     * he opens is a different matter: a note saved in a Windows code page is still a note he
     * wants to read, so this asks only whether the bytes look like text - no zero bytes and
     * almost no control characters - and lets the reader deal with the encoding.
     *
     * It answers both halves of what he reported: a source file with an ending the app has
     * never heard of is text and opens, and a file called .txt that is really a picture does
     * not, because its bytes say so.
     */
    fun looksLikeText(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return true
        // A UTF-16 file is half zero bytes, and it is still text.
        if (bytes.size >= 2) {
            val first = bytes[0].toInt() and 0xFF
            val second = bytes[1].toInt() and 0xFF
            if ((first == 0xFF && second == 0xFE) || (first == 0xFE && second == 0xFF)) return true
        }
        val probe = minOf(bytes.size, 8 * 1024)
        var controls = 0
        for (index in 0 until probe) {
            val value = bytes[index].toInt() and 0xFF
            when {
                value == 0 -> return false
                // Tab, newline, form feed and carriage return belong in text; DEL and the
                // rest of the control range do not, and a file made of them is not a note.
                value == 0x7F -> controls++
                value < 0x20 && value != 0x09 && value != 0x0A && value != 0x0C && value != 0x0D ->
                    controls++
            }
        }
        // Two percent is generous for a text file and far below what a binary gives: a
        // picture, an archive or an APK is well past it within the first few bytes.
        return controls * 100 <= probe * 2
    }

    fun decode(bytes: ByteArray): Decoded {
        if (bytes.isEmpty()) return Decoded.Text("")
        if (bytes.size >= 2) {
            val first = bytes[0].toInt() and 0xFF
            val second = bytes[1].toInt() and 0xFF
            // UTF-16 little and big endian, and UTF-32, all start with a mark of their own.
            if ((first == 0xFF && second == 0xFE) || (first == 0xFE && second == 0xFF)) {
                return Decoded.Refused(Refusal.UTF16)
            }
            if (bytes.size >= 4 && first == 0x00 && second == 0x00) {
                return Decoded.Refused(Refusal.UTF16)
            }
        }
        // A zero byte in the first few kilobytes is what binary looks like as text. The
        // check is on a prefix because a text file may hold one later, in a stray byte.
        val probe = minOf(bytes.size, 8 * 1024)
        for (index in 0 until probe) {
            if (bytes[index].toInt() == 0) return Decoded.Refused(Refusal.BINARY)
        }
        val decoder = Charset.forName("UTF-8").newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val text = try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (error: CharacterCodingException) {
            return Decoded.Refused(Refusal.NOT_UTF8)
        }
        // A byte order mark is not part of the text: two files that differ only by one saved
        // with it and one without are the same file, and used to differ on their first line.
        return Decoded.Text(if (text.startsWith(BOM_UTF8)) text.substring(1) else text)
    }
}
