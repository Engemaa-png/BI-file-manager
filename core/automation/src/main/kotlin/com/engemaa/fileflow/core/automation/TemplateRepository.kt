package com.engemaa.fileflow.core.automation

/**
 * Where a templates repository lives, read from what he typed.
 *
 * Only a public GitHub repository is accepted, and only its owner and name: a URL with
 * anything more in it (a branch, a folder, a query) is refused rather than guessed at,
 * because the file the app reads is a fixed one at the root of the repository.
 */
object TemplateRepository {

    /** A repository, once it is known which one he meant. */
    data class Where(val owner: String, val name: String) {

        /** The page a person would open, for showing what this is. */
        val page: String = "https://github.com/" + owner + "/" + name

        /** One file in the repository, at its default branch, as raw text. */
        fun raw(path: String): String =
            "https://raw.githubusercontent.com/" + owner + "/" + name + "/HEAD/" +
                path.trim().trimStart('/')
    }

    /** The file a repository must hold at its root for the app to read it. */
    const val MANIFEST = "manifest.json"

    private val PART = Regex("[A-Za-z0-9._-]+")

    /**
     * The repository in [text], or null when it is not one.
     *
     * Accepted: "owner/repo", "https://github.com/owner/repo", the same with a trailing
     * slash or ".git", and "git@github.com:owner/repo.git" from a clone button.
     */
    fun parse(text: String): Where? {
        var rest = text.trim()
        if (rest.isEmpty()) return null
        if (rest.startsWith("git@github.com:")) rest = rest.removePrefix("git@github.com:")
        listOf("https://", "http://").forEach { scheme ->
            if (rest.startsWith(scheme)) rest = rest.removePrefix(scheme)
        }
        if (rest.startsWith("www.")) rest = rest.removePrefix("www.")
        if (rest.startsWith("github.com/")) rest = rest.removePrefix("github.com/")
        if (rest.contains('?') || rest.contains('#') || rest.contains(' ')) return null
        rest = rest.trimEnd('/')
        if (rest.endsWith(".git")) rest = rest.removeSuffix(".git")
        val parts = rest.split('/')
        if (parts.size != 2) return null
        val owner = parts[0]
        val name = parts[1]
        if (!PART.matches(owner) || !PART.matches(name)) return null
        if (owner == "." || owner == ".." || name == "." || name == "..") return null
        return Where(owner = owner, name = name)
    }
}
