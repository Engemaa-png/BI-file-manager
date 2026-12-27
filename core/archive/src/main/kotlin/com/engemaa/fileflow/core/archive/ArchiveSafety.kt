package com.engemaa.fileflow.core.archive

/**
 * The line between what stops an extraction and what only gets said.
 *
 * He wrote two rules that meet here: warn about suspicious content, and cancel the whole
 * extraction when something is dangerous. Read together, they are two different answers for
 * two different things, and the difference is whether carrying on can hurt the phone or the
 * files around it.
 *
 * - A path that escapes the target, a decompression bomb, and an entry that is a link or a
 *   device instead of a file are refusals. Each of them can write outside the folder, fill
 *   the phone, or point at something that is not the file it claims to be, so there is no
 *   safe way to carry on.
 * - An APK inside the archive is a warning. It is a normal file that many archives hold -
 *   his own, constantly, because he builds them - and refusing his own archive for holding
 *   his own build would be the app being wrong about the world. The list says what it is and
 *   the extraction continues.
 */
object ArchiveSafety {

    /** What an entry is, once its type has been read. */
    enum class EntryKind {
        FILE,
        DIRECTORY,

        /** A link to somewhere else, which would be followed by anything written through it. */
        LINK,

        /** A pipe or a socket: not something a file manager can write out. */
        SPECIAL,

        /** A device node. */
        DEVICE,

        /** A type this app does not know, which it therefore will not write. */
        UNKNOWN,
    }

    /**
     * Whether an entry of [kind] may be written.
     *
     * Only files and folders. A link is refused rather than followed, because following one
     * is how an archive writes outside the folder it was taken into without a single ".."
     * in any name: the link sits inside, and what is written through it does not.
     */
    fun mayBeWritten(kind: EntryKind): Boolean =
        kind == EntryKind.FILE || kind == EntryKind.DIRECTORY

    /** The refusal for an entry this app will not write, or null when it is writable. */
    fun refusalFor(kind: EntryKind): ArchiveProblem? =
        if (mayBeWritten(kind)) null else ArchiveProblem.UNSAFE_ENTRY_TYPE

    /**
     * What to say about an archive without stopping it.
     *
     * Kept as a list so a second warning costs nothing to add, and so the screen can show
     * them together with the file list rather than one at a time.
     */
    fun warningsFor(entries: List<ZipEntryInfo>): List<ArchiveWarning> {
        val found = mutableListOf<ArchiveWarning>()
        if (entries.any { it.path.endsWith(".apk", ignoreCase = true) }) {
            found += ArchiveWarning.APK_INSIDE
        }
        return found
    }
}

/** Something worth saying about an archive that does not stop it being opened. */
enum class ArchiveWarning {
    /** The archive holds an Android app package. */
    APK_INSIDE,
}
