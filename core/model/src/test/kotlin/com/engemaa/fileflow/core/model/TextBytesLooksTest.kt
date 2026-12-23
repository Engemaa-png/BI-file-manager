package com.engemaa.fileflow.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Whether a file's bytes are text, which is what the editor decides by now.
 *
 * He reported both halves of this: a .py or a .cpp would not open because the app went by the
 * ending, and a file called .txt opened even when what was inside it was not text. These are
 * the two sides of one answer, so they are tested together.
 */
class TextBytesLooksTest {

    @Test
    fun `source files are text, whatever they are called`() {
        assertTrue(TextBytes.looksLikeText("import os\nprint(os.getcwd())\n".toByteArray()))
        assertTrue(TextBytes.looksLikeText("#include <iostream>\nint main() { return 0; }\n".toByteArray()))
        assertTrue(TextBytes.looksLikeText("{\"a\": 1, \"b\": [true, null]}".toByteArray()))
    }

    @Test
    fun `a note in any encoding is text`() {
        assertTrue(TextBytes.looksLikeText("ملاحظة بالعربي".toByteArray()))
        assertTrue(TextBytes.looksLikeText("Grüße, naïve café".toByteArray()))
        // UTF-16 little endian, which is half zero bytes and still a note.
        val utf16 = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "hello".toByteArray(Charsets.UTF_16LE)
        assertTrue(TextBytes.looksLikeText(utf16))
        // A Windows code page byte, which is not valid UTF-8 and is still text.
        assertTrue(TextBytes.looksLikeText(byteArrayOf(0xE4.toByte(), 0x72, 0x67, 0x65, 0x72)))
    }

    @Test
    fun `a picture called txt is not text`() {
        val png = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D,
        )
        assertFalse(TextBytes.looksLikeText(png))
        val zip = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00, 0x08, 0x00)
        assertFalse(TextBytes.looksLikeText(zip))
        val pdf = "%PDF-1.7\n".toByteArray() + byteArrayOf(0x00, 0x25, 0xE2.toByte(), 0xE3.toByte())
        assertFalse(TextBytes.looksLikeText(pdf))
    }

    @Test
    fun `a file of control characters is not a note`() {
        assertFalse(TextBytes.looksLikeText(ByteArray(64) { 0x01 }))
    }

    @Test
    fun `an empty file is text`() {
        assertTrue(TextBytes.looksLikeText(ByteArray(0)))
    }

    @Test
    fun `a zero byte in the first few kilobytes makes it binary`() {
        val body = "the first line of a note\n".repeat(40).toByteArray()
        assertTrue(TextBytes.looksLikeText(body))
        assertFalse(TextBytes.looksLikeText(body + byteArrayOf(0x00)))
    }
}
