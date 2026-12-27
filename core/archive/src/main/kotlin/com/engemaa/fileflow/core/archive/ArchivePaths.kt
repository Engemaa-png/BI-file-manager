package com.engemaa.fileflow.core.archive

/**
 * Entry path checks. An archive is untrusted input: an entry called
 * "../../databases/app.db" must never be written, and neither must an
 * absolute path or a Windows drive path.
 *
 * The check works the way the file system does rather than by looking for ".." in the
 * string. An entry's steps are resolved as if it were walked from the target folder - each
 * ".." takes one step back - and the answer is the path that is left. Anything that would
 * step above the folder is an escape; anything that resolves to a place inside it is
 * written, even when the name it arrived under had a ".." in the middle of it, because
 * "a/../b" and "b" are the same file and refusing the first would be refusing his own
 * archive for a spelling.
 */
object ArchivePaths {

    private val backslash = 92.toChar()
    private val nul = 0.toChar()

    /** What a name turned out to be once its steps were worked out. */
    private sealed interface Judgement

    /** A path that stays under the folder, and what it resolves to. */
    private data class Inside(val path: String) : Judgement

    /** A name that resolves to nothing at all: "", ".", "./". Harmless and useless. */
    private data object Nothing : Judgement

    /** A path that leaves the folder it would be written into. */
    private data object Escapes : Judgement

    /**
     * Returns the safe relative path for [rawPath], or null when the entry
     * must not be written at all.
     */
    fun sanitizeOrNull(rawPath: String): String? = (judge(rawPath) as? Inside)?.path

    fun isSafe(rawPath: String): Boolean = judge(rawPath) is Inside

    /**
     * True when the entry is trying to leave the folder it would be written into.
     *
     * This is narrower than "not safe to write": an entry called "./" or one with a name
     * too long for the file system is dropped quietly, because it is only useless. This
     * answers the different question the extraction acts on - is this archive attacking
     * the folder it is being opened in - and only the escapes count: an absolute path, a
     * Windows drive path, a byte that ends the path early, or a step up out of the folder.
     */
    fun isDangerous(rawPath: String): Boolean = judge(rawPath) is Escapes

    /** True when [path] is a folder that contains one of the [selection] entries. */
    fun isSelectedFolder(path: String, selection: Set<String>): Boolean =
        selection.any { it.startsWith(path + "/") }

    private fun judge(rawPath: String): Judgement {
        val unified = rawPath.replace(backslash, '/')
        if (unified.isEmpty()) return Nothing
        // An absolute path is an escape whatever else it says: it does not start from the
        // folder being written into, so there is nothing to resolve it against.
        if (unified.startsWith("/")) return Escapes
        if (unified.length > 1 && unified[1] == ':') return Escapes
        if (unified.contains(nul)) return Escapes

        val steps = ArrayDeque<String>()
        for (part in unified.split('/')) {
            when (part) {
                "", "." -> continue
                ".." -> {
                    // A step up from the top of the target is out of it. Anywhere else it
                    // only cancels the step before it.
                    if (steps.isEmpty()) return Escapes
                    steps.removeLast()
                }
                else -> {
                    if (part.length > 255) return Nothing
                    steps.addLast(part)
                }
            }
        }
        if (steps.isEmpty()) return Nothing
        val path = steps.joinToString("/")
        if (path.length > MAX_PATH_LENGTH) return Nothing
        return Inside(path)
    }

    private const val MAX_PATH_LENGTH = 1024
}
