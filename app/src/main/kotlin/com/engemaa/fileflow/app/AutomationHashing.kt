package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.automation.AutomationFile
import java.io.File
import java.security.MessageDigest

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
        val digest = MessageDigest.getInstance("SHA-256")
        target.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    } catch (error: Exception) {
        null
    }
}
