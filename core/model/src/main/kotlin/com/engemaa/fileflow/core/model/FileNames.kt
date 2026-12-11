package com.engemaa.fileflow.core.model

/**
 * File name rules shared by every provider and by the archive code, so a name
 * that one part of the app accepts is never rejected by another.
 */
object FileNames {

    const val MAX_LENGTH = 255

    private val forbidden = charArrayOf('/', '\\', '\u0000')

    /** True when [name] can be created on a local Android provider. */
    fun isValid(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_LENGTH) return false
        if (trimmed == "." || trimmed == "..") return false
        return trimmed.none { character ->
            character in forbidden || character.isISOControl()
        }
    }

    /** Trims what users never mean to type; does not otherwise rewrite the name. */
    fun normalize(name: String): String = name.trim()

    /**
     * Extension without the dot, or "" when there is none.
     * A dotfile such as ".gitignore" has no extension.
     */
    fun extensionOf(name: String, isDirectory: Boolean = false): String {
        if (isDirectory) return ""
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.length - 1) return ""
        return name.substring(dot + 1)
    }

    /** Name without its extension. */
    fun baseName(name: String, isDirectory: Boolean = false): String {
        if (isDirectory) return name
        val dot = name.lastIndexOf('.')
        if (dot <= 0) return name
        return name.substring(0, dot)
    }

    /** "notes.txt" + 1 -> "notes (1).txt" */
    fun withSuffix(name: String, index: Int, isDirectory: Boolean = false): String {
        val base = baseName(name, isDirectory)
        val extension = extensionOf(name, isDirectory)
        return if (extension.isEmpty()) "$base ($index)" else "$base ($index).$extension"
    }

    /**
     * First free name in [taken], starting from [name] and adding a counter.
     * Comparison ignores case because Android storage usually does too.
     */
    fun uniqueName(name: String, taken: Set<String>, isDirectory: Boolean = false): String {
        val lowered = taken.mapTo(HashSet()) { it.lowercase() }
        if (name.lowercase() !in lowered) return name
        var counter = 1
        while (true) {
            val candidate = withSuffix(name, counter, isDirectory)
            if (candidate.lowercase() !in lowered) return candidate
            counter++
        }
    }
}
