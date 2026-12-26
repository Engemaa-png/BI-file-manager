package com.engemaa.fileflow.core.archive

import java.io.InputStream

/**
 * An input stream that counts the bytes that came out of it.
 *
 * The bomb check needs to know how many bytes an archive has handed over so far, so the
 * two can be compared: an archive whose contents are hundreds of times its own bytes is a
 * bomb, whatever its entry names say. The count sits under the archive reader, so what it
 * sees is the compressed side of the file - the only number an attacker cannot inflate.
 */
internal class CountingInputStream(private val wrapped: InputStream) : InputStream() {

    /** How many bytes have been read from [wrapped] since it was created. */
    var count: Long = 0L
        private set

    override fun read(): Int {
        val byte = wrapped.read()
        if (byte >= 0) count++
        return byte
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val read = wrapped.read(buffer, offset, length)
        if (read > 0) count += read
        return read
    }

    override fun skip(amount: Long): Long {
        val skipped = wrapped.skip(amount)
        if (skipped > 0) count += skipped
        return skipped
    }

    override fun available(): Int = wrapped.available()

    override fun close() = wrapped.close()
}
