package com.engemaa.fileflow.app.data

import com.engemaa.fileflow.app.screens.TextFiles

/**
 * What another app handed Catfe, and what the app should do with it.
 *
 * He asked for this the plain way: accept any file, and work out what it is rather than
 * trusting the label. So the type and the name are hints, and the first bytes are the
 * evidence: a ZIP that arrived as octet-stream is still an archive, a note that arrived as
 * application/octet-stream is still a note, and a picture is named as one the app cannot
 * open instead of landing him on an empty screen.
 *
 * The decisions are here rather than in the activity so they can be tested without one.
 */
object IncomingFile {

    /** What a handed-over file is, as far as the app can tell. */
    enum class Kind {
        /** A zip, 7z, rar or tar, which opens as a place. */
        ARCHIVE,

        /** A CatScript rule, which opens in the editor. */
        SCRIPT,

        /** Text the app can show and write back. */
        TEXT,

        /** Something the app has no way to show, which it says rather than swallowing. */
        UNKNOWN,
    }

    private val ARCHIVE_TYPES = setOf(
        "application/zip",
        "application/x-zip-compressed",
        "application/x-7z-compressed",
        "application/x-rar-compressed",
        "application/vnd.rar",
        "application/x-tar",
    )

    /** Whether the intent is one that asks this app to open something. */
    fun isView(action: String?): Boolean =
        action == android.content.Intent.ACTION_VIEW

    /** Whether a viewed file is an archive, by type or by its ending. */
    fun isArchive(type: String?, name: String?): Boolean {
        if (type?.lowercase() in ARCHIVE_TYPES) return true
        val ending = TextFiles.extensionOf(name)
        return ending == "zip" || ending == "7z" || ending == "rar" || ending == "tar"
    }

    /** Whether a viewed file is a CatScript rule: a .cat file, whatever type it claims. */
    fun isScript(name: String?): Boolean = TextFiles.extensionOf(name) == "cat"

    /** Whether a viewed file is a text to read in the editor. */
    fun isText(type: String?, name: String?): Boolean =
        !isArchive(type, name) && !isScript(name) && TextFiles.wantsIncoming(name, type)

    /**
     * What to do with what arrived.
     *
     * [head] is the first bytes of the file, or null when they could not be read. The
     * contents win over the label, because the label is what other apps get wrong: a file
     * manager sends octet-stream for everything, and a browser sends text/plain for a
     * download it has not looked at.
     */
    fun kindOf(type: String?, name: String?, head: ByteArray?): Kind {
        // A rule is a rule by its name: it is our own format and its ending is the promise.
        if (isScript(name)) return Kind.SCRIPT
        val sniffed = sniff(head)
        if (sniffed == Kind.ARCHIVE) return Kind.ARCHIVE
        if (isArchive(type, name)) return Kind.ARCHIVE
        if (sniffed == Kind.TEXT) return Kind.TEXT
        if (isText(type, name)) return Kind.TEXT
        return Kind.UNKNOWN
    }

    /**
     * What the first bytes say the file is.
     *
     * Only the formats the app can actually open are recognised here, plus "this is text",
     * which is what lets a note with no ending and no useful type reach the editor.
     */
    private fun sniff(head: ByteArray?): Kind {
        if (head == null || head.isEmpty()) return Kind.UNKNOWN
        if (startsWith(head, 0x50, 0x4B, 0x03, 0x04)) return Kind.ARCHIVE // PK.. a zip
        if (startsWith(head, 0x50, 0x4B, 0x05, 0x06)) return Kind.ARCHIVE // an empty zip
        if (startsWith(head, 0x37, 0x7A, 0xBC, 0xAF, 0x27, 0x1C)) return Kind.ARCHIVE // 7z
        if (startsWith(head, 0x52, 0x61, 0x72, 0x21, 0x1A, 0x07)) return Kind.ARCHIVE // Rar!
        // tar keeps its signature 257 bytes in, so a short read cannot see it: the name is
        // the only clue for a small tar, which is why the ending is still checked above.
        if (head.size >= 262 && startsAt(head, 257, 0x75, 0x73, 0x74, 0x61, 0x72)) {
            return Kind.ARCHIVE // ustar
        }
        return if (looksLikeText(head)) Kind.TEXT else Kind.UNKNOWN
    }

    private fun startsWith(bytes: ByteArray, vararg expected: Int): Boolean =
        startsAt(bytes, 0, *expected)

    private fun startsAt(bytes: ByteArray, offset: Int, vararg expected: Int): Boolean {
        if (bytes.size < offset + expected.size) return false
        expected.forEachIndexed { index, value ->
            if (bytes[offset + index].toInt() and 0xFF != value) return false
        }
        return true
    }

    /**
     * Whether the first bytes read as text.
     *
     * A binary file almost always carries a zero byte in its first few hundred, and text in
     * any script - Arabic, German, English - does not. A handful of control characters are
     * allowed for the ones a note really contains, such as a tab or a newline.
     */
    private fun looksLikeText(head: ByteArray): Boolean {
        var controls = 0
        for (byte in head) {
            val value = byte.toInt() and 0xFF
            if (value == 0) return false
            if (value < 0x09 || (value in 0x0E..0x1F)) controls++
        }
        return controls * 20 <= head.size
    }
}
