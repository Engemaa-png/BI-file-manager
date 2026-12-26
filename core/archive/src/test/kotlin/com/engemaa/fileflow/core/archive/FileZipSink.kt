package com.engemaa.fileflow.core.archive

import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Writes extracted entries into a real folder, so tests can inspect them.
 *
 * It stages the way the app does: an entry is written under a temporary name and only
 * appears under its own name once it is whole, which is what makes a test able to prove
 * that a refused or failed entry leaves nothing behind.
 */
class FileZipSink(private val root: File) : ZipSink {

    val written = mutableListOf<String>()

    override fun createDirectory(path: String) {
        File(root, path).mkdirs()
        written += path
    }

    override fun openEntry(path: String): OutputStream {
        val file = File(root, stagedName(path))
        file.parentFile?.mkdirs()
        written += path
        return FileOutputStream(file)
    }

    override fun commitEntry(path: String) {
        File(root, stagedName(path)).renameTo(File(root, path))
    }

    override fun discardEntry(path: String) {
        File(root, stagedName(path)).delete()
    }

    /** Anything still sitting under a temporary name, which should always be nothing. */
    fun leftovers(): List<String> = root.walkTopDown()
        .filter { it.isFile && it.name.endsWith(STAGED_SUFFIX) }
        .map { it.relativeTo(root).path }
        .toList()

    private fun stagedName(path: String): String = path + STAGED_SUFFIX

    private companion object {
        const val STAGED_SUFFIX = ".part"
    }
}
