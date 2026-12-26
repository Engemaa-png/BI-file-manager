package com.engemaa.fileflow.core.archive

/**
 * Entry path checks. An archive is untrusted input: an entry called
 * "../../databases/app.db" must never be written, and neither must an
 * absolute path or a Windows drive path.
 */
object ArchivePaths {

    private val backslash = 92.toChar()
    private val nul = 0.toChar()

    /**
     * Returns the safe relative path for [rawPath], or null when the entry
     * must not be written at all.
     */
    fun sanitizeOrNull(rawPath: String): String? {
        val unified = rawPath.replace(backslash, '/')
        if (unified.isEmpty()) return null
        if (unified.startsWith("/")) return null
        if (unified.length > 1 && unified[1] == ':') return null
        if (unified.contains(nul)) return null

        val parts = unified.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty()) return null
        if (parts.any { it == ".." }) return null
        if (parts.any { it.length > 255 }) return null

        val normalized = parts.joinToString("/")
        if (normalized.length > 1024) return null
        return normalized
    }

    fun isSafe(rawPath: String): Boolean = sanitizeOrNull(rawPath) != null

    /**
     * True when the entry is trying to leave the folder it would be written into.
     *
     * This is narrower than "not safe to write": an entry called "./" or one with a name
     * too long for the file system is dropped quietly, because it is only useless. This
     * answers the different question the extraction acts on - is this archive attacking
     * the folder it is being opened in - and only the escapes count: an absolute path, a
     * Windows drive path, a byte that ends the path early, or a step up out of the folder.
     */
    fun isDangerous(rawPath: String): Boolean {
        val unified = rawPath.replace(backslash, '/')
        if (unified.isEmpty()) return false
        if (unified.startsWith("/")) return true
        if (unified.length > 1 && unified[1] == ':') return true
        if (unified.contains(nul)) return true
        return unified.split('/').any { it == ".." }
    }

    /** True when [path] is a folder that contains one of the [selection] entries. */
    fun isSelectedFolder(path: String, selection: Set<String>): Boolean =
        selection.any { it.startsWith(path + "/") }
}
