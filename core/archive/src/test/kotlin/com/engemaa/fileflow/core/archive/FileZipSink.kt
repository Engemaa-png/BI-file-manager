package com.engemaa.fileflow.core.archive

import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/** Writes extracted entries into a real folder, so tests can inspect them. */
class FileZipSink(private val root: File) : ZipSink {

    val written = mutableListOf<String>()

    override fun createDirectory(path: String) {
        File(root, path).mkdirs()
        written += path
    }

    override fun openEntry(path: String): OutputStream {
        val file = File(root, path)
        file.parentFile?.mkdirs()
        written += path
        return FileOutputStream(file)
    }
}
