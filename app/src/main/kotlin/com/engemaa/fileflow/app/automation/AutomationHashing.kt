package com.engemaa.fileflow.app.automation

import com.engemaa.fileflow.core.automation.AutomationFile
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import com.engemaa.fileflow.app.read

/**
 * The content hash a contents condition compares against, or null when it cannot be read.
 *
 * Only called for files whose other conditions already let them through, so a folder
 * of thousands of files is not read end to end for one rule. A file that cannot be
 * read has no hash, which leaves "matches this content" unsatisfied rather than
 * guessing.
 */
internal fun contentHashOf(file: AutomationFile): String? =
    sha256OfFile(File(file.folderPath, file.name))

/** The SHA-256 of a file's bytes, or null when it cannot be read. */
internal fun sha256OfFile(target: File): String? {
    if (!target.isFile) return null
    return try {
        target.inputStream().use { input -> sha256Of(input) }
    } catch (error: Exception) {
        null
    }
}

/**
 * The SHA-256 of everything a stream gives, in lower-case hex, or null when it fails.
 *
 * This is the same number the contents condition compares against, so a hash read from a
 * picked file is the hash the rule will look for. The stream is read in blocks: the file a
 * person picks can be far larger than the memory it would take to hold it.
 */
internal fun sha256Of(input: InputStream): String? = try {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val read = input.read(buffer)
        if (read <= 0) break
        digest.update(buffer, 0, read)
    }
    digest.digest().joinToString("") { byte -> "%02x".format(byte) }
} catch (error: Exception) {
    null
}
