package com.engemaa.fileflow.app

/**
 * What a typed folder path turned out to be.
 *
 * A path he types is a claim, not a fact: it may be misspelled, point at a file, or name
 * somewhere that is not there. The app answers with one of these and nothing else, so the
 * sentence under the field and the button that opens the folder always agree.
 */
internal enum class TypedPathResult {
    /** A folder that exists and can be opened. */
    OK,

    /** Nothing typed yet. */
    EMPTY,

    /** Not a full path, so there is nothing to look for. */
    NOT_ABSOLUTE,

    /** A full path, but nothing is there. */
    NOT_FOUND,

    /** Something is there, and it is a file rather than a folder. */
    NOT_A_FOLDER,
}

/**
 * Reading a folder path someone typed.
 *
 * It is kept apart from the screen and from the filesystem so the rules can be tested without
 * a device: what counts as a full path, what a trailing slash means, and what "~" stands for
 * are decisions, and decisions that are only tested by tapping are decisions that break
 * quietly.
 */
internal object TypedPath {

    /**
     * Tidies what he typed into the path the app will use.
     *
     * "~" stands for the storage the app opens at, because that is the shorthand people
     * already type, and a trailing slash is dropped so "/DCIM/" and "/DCIM" are one place
     * rather than two entries in the trail.
     */
    fun normalise(typed: String, home: String?): String {
        var path = typed.trim()
        if (path.startsWith("~")) {
            path = (home ?: "") + path.removePrefix("~")
        }
        while (path.length > 1 && path.endsWith("/")) {
            path = path.dropLast(1)
        }
        return path
    }

    /** The folder's own name, for the trail and for the tab. */
    fun folderName(path: String): String {
        val tidy = path.trimEnd('/')
        // A root has no last name, so it says itself rather than nothing.
        if (tidy.isEmpty()) return path.ifEmpty { "/" }
        return tidy.substringAfterLast('/').ifEmpty { tidy }
    }

    /** What the typed path is, asked of the filesystem through the two questions it needs. */
    fun check(
        typed: String,
        home: String?,
        exists: (String) -> Boolean,
        isDirectory: (String) -> Boolean,
    ): TypedPathResult {
        // A tilde with nothing to expand to is not a path the app can use, and silently
        // turning it into "/DCIM" would open somewhere he did not ask for.
        if (typed.trim().startsWith("~") && home == null) return TypedPathResult.NOT_ABSOLUTE
        val path = normalise(typed, home)
        return when {
            path.isEmpty() -> TypedPathResult.EMPTY
            !path.startsWith("/") -> TypedPathResult.NOT_ABSOLUTE
            !exists(path) -> TypedPathResult.NOT_FOUND
            !isDirectory(path) -> TypedPathResult.NOT_A_FOLDER
            else -> TypedPathResult.OK
        }
    }

    /** The line under the field: what is wrong, or what will happen. */
    fun message(result: TypedPathResult, path: String): String = when (result) {
        TypedPathResult.OK -> "Opens " + folderName(path)
        TypedPathResult.EMPTY -> "Type the full path of a folder, starting with /."
        TypedPathResult.NOT_ABSOLUTE -> "A full path starts with /, like /storage/emulated/0/DCIM."
        TypedPathResult.NOT_FOUND -> "There is nothing at that path."
        TypedPathResult.NOT_A_FOLDER -> "That path is a file, not a folder."
    }
}
