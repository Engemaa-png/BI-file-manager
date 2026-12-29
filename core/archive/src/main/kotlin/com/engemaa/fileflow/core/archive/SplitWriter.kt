package com.engemaa.fileflow.core.archive

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * An output stream that moves on to the next volume when it is told to.
 *
 * A split archive is not one file cut anywhere: a volume has to end between two entries, or
 * the entry that straddles it is unreadable on the other side. So the writer never cuts by
 * itself - the creator calls [rollPoint] between entries, and only there does a volume end.
 * What is left open at the end is the last volume, which is the one that carries the index.
 */
internal class VolumeStream(
    private val directory: File,
    private val baseName: String,
    private val partBytes: Long,
) : OutputStream() {

    private val volumes = mutableListOf<File>()
    private var current: OutputStream? = null
    private var inVolume = 0L

    /** Ends this volume and starts the next one, when this one is full enough. */
    fun rollPoint() {
        val open = current
        if (open == null) {
            openNext()
            return
        }
        if (inVolume < partBytes) return
        open.close()
        current = null
        openNext()
    }

    override fun write(one: Int) {
        val open = current ?: return
        open.write(one)
        inVolume++
    }

    override fun write(bytes: ByteArray, offset: Int, length: Int) {
        val open = current ?: return
        open.write(bytes, offset, length)
        inVolume += length
    }

    override fun flush() {
        current?.flush()
    }

    override fun close() {
        current?.close()
        current = null
    }

    /** The volumes written so far, in the order they were written. */
    fun volumes(): List<File> = volumes.toList()

    private fun openNext() {
        val file = File(directory, baseName + ".part" + (volumes.size + 1))
        volumes += file
        current = BufferedOutputStream(FileOutputStream(file))
        inVolume = 0L
    }
}

/**
 * Cuts a finished archive into plain byte ranges.
 *
 * This is the right shape for a 7z and for a tar, and only for them: neither format puts
 * anything in the middle of its bytes that has to stay in one piece, which is why
 * `photos.7z.001` is what 7-Zip itself writes. A ZIP is not cut this way - see
 * [ZipCreator.createSplit], which ends its volumes between entries instead.
 */
object VolumeCutter {

    fun cut(whole: File, directory: File, baseName: String, partBytes: Long): List<File> {
        val volumes = mutableListOf<File>()
        var index = 0
        whole.inputStream().use { input ->
            var left = whole.length()
            while (left > 0 || volumes.isEmpty()) {
                index++
                val file = File(directory, baseName + ".part" + index)
                volumes += file
                val take = if (left > partBytes) partBytes else left
                file.outputStream().use { output ->
                    var remaining = take
                    val buffer = ByteArray(64 * 1024)
                    while (remaining > 0) {
                        val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        remaining -= read
                    }
                }
                left -= take
                if (take == 0L) break
            }
        }
        return volumes
    }
}
