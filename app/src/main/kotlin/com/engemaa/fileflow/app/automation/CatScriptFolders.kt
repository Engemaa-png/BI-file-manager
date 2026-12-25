package com.engemaa.fileflow.app.automation

import java.io.File

/**
 * The folder names the script editor offers while a from line is being written.
 *
 * It offers what is really there and nothing else: the list comes from reading the folder the
 * typed path points into, so a suggestion is a path that exists rather than a guess. When the
 * folder cannot be read - no permission, or it is gone - there are no suggestions, because an
 * invented path would be worse than an empty row.
 */
internal object CatScriptFolders {

    /** What is typed so far inside the last `from "` of the script, or null when there is none. */
    fun typedPath(script: String): String? {
        val at = script.lastIndexOf("from \"")
        if (at < 0) return null
        val start = at + "from \"".length
        val end = script.indexOf('"', start)
        return if (end < 0) script.substring(start) else script.substring(start, end)
    }

    /**
     * The folders under [typed] that continue it, most useful first.
     *
     * A blank path offers the folders inside [fallback], which is where he already was, so the
     * first suggestion is nearly always the right one.
     */
    fun suggest(
        typed: String,
        fallback: String,
        list: (String) -> List<String> = ::listFolders,
        limit: Int = 8,
    ): List<String> {
        // A path that ends in a slash is asking what is inside it, not what continues it.
        val inside = typed.endsWith("/")
        val cleaned = typed.trimEnd('/')
        val parent = when {
            cleaned.isEmpty() -> fallback.trimEnd('/')
            inside -> cleaned
            else -> cleaned.substringBeforeLast('/', "")
        }
        val prefix = if (cleaned.isEmpty() || inside) "" else cleaned.substringAfterLast('/')
        val base = when {
            parent.isEmpty() -> "/"
            else -> parent
        }
        return list(base)
            .filter { name -> prefix.isEmpty() || name.startsWith(prefix, ignoreCase = true) }
            .sorted()
            .take(limit)
            .map { name -> if (base == "/") "/$name" else "$base/$name" }
    }

    /** The folders inside one place, or nothing when it cannot be read. */
    private fun listFolders(path: String): List<String> {
        val folder = File(path)
        if (!folder.isDirectory || !folder.canRead()) return emptyList()
        return folder.listFiles()
            ?.filter { it.isDirectory }
            ?.map { it.name }
            ?: emptyList()
    }
}
