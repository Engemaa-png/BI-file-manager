package com.engemaa.fileflow.core.archive

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * A sink that keeps one entry's bytes in memory instead of writing them anywhere.
 *
 * Opening a file from inside an archive that is protected, or that is a RAR, cannot use the
 * plain reader: both go through their own extractor, and an extractor writes into a sink. This
 * is that sink, capped at the same size a preview reads, so opening a file inside an archive
 * costs no disk and can never pull a whole big archive into memory.
 */
class MemoryZipSink(private val maxBytes: Int) : ZipSink {

    private val buffer = object : ByteArrayOutputStream() {
        var cut = false

        override fun write(b: ByteArray, off: Int, len: Int) {
            val room = maxBytes - size()
            if (room <= 0) {
                cut = true
                return
            }
            if (len > room) {
                cut = true
                super.write(b, off, room)
            } else {
                super.write(b, off, len)
            }
        }

        override fun write(b: Int) {
            write(byteArrayOf(b.toByte()), 0, 1)
        }
    }

    /** True when an entry was opened, so an empty result is told apart from a missing one. */
    var wrote = false
        private set

    /** True when the entry was bigger than the cap and only its beginning is here. */
    val partial: Boolean get() = buffer.cut

    fun bytes(): ByteArray = buffer.toByteArray()

    override fun createDirectory(path: String) = Unit

    override fun openEntry(path: String): OutputStream {
        wrote = true
        return buffer
    }
}
