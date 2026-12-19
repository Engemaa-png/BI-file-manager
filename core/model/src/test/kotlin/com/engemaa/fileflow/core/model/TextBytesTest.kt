package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a file's bytes are, before two of them are compared.
 *
 * The two failures this guards against are both silent ones: a byte order mark making the
 * same file differ on its first line, and text in another encoding coming out as rubbish
 * that reads as a difference.
 */
class TextBytesTest {

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun `plain utf-8 is text`() {
        val decoded = TextBytes.decode("hello\nthere".toByteArray(Charsets.UTF_8))
        assertEquals("hello\nthere", (decoded as TextBytes.Decoded.Text).text)
    }

    @Test
    fun `a byte order mark is not part of the text`() {
        val withMark = bytes(0xEF, 0xBB, 0xBF) + "one\ntwo".toByteArray(Charsets.UTF_8)
        val decoded = TextBytes.decode(withMark) as TextBytes.Decoded.Text
        assertEquals("one\ntwo", decoded.text)
    }

    @Test
    fun `utf-16 is refused rather than decoded as rubbish`() {
        val decoded = TextBytes.decode(bytes(0xFF, 0xFE, 0x68, 0x00, 0x69, 0x00))
        assertEquals(
            TextBytes.Refusal.UTF16,
            (decoded as TextBytes.Decoded.Refused).reason,
        )
    }

    @Test
    fun `bytes that are not utf-8 are refused`() {
        // 0xE9 alone is the Windows-1256 and Latin-1 form of an accented letter, and is not a
        // valid UTF-8 sequence on its own.
        val decoded = TextBytes.decode(bytes(0x63, 0x61, 0x66, 0xE9))
        assertEquals(
            TextBytes.Refusal.NOT_UTF8,
            (decoded as TextBytes.Decoded.Refused).reason,
        )
    }

    @Test
    fun `a zero byte early on is binary`() {
        val decoded = TextBytes.decode(bytes(0x50, 0x4B, 0x00, 0x04, 0x41))
        assertEquals(
            TextBytes.Refusal.BINARY,
            (decoded as TextBytes.Decoded.Refused).reason,
        )
    }

    @Test
    fun `an empty file is empty text, not a refusal`() {
        val decoded = TextBytes.decode(ByteArray(0))
        assertTrue((decoded as TextBytes.Decoded.Text).text.isEmpty())
    }
}
