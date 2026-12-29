package com.engemaa.fileflow.core.archive

import java.io.InputStream
import java.io.OutputStream

/** One entry inside an archive, after its path has been checked. */
data class ZipEntryInfo(
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val compressedSize: Long,
    val lastModified: Long,
)

/**
 * Guards against archive bombs and runaway extraction. The defaults are
 * generous enough for real work and small enough that a crafted file cannot
 * fill the device.
 */
data class ArchiveLimits(
    val maxEntries: Int = 20_000,
    val maxEntryBytes: Long = 1L * 1024 * 1024 * 1024,
    val maxTotalUncompressedBytes: Long = 2L * 1024 * 1024 * 1024,
    val maxPathLength: Int = 1024,
    /**
     * The most an archive may grow past its own size before it is treated as a bomb.
     *
     * This is the ratio check he asked for, next to the plain size and count limits. The
     * plain limits are the ones that protect the phone; this one exists so the app can
     * name the attack instead of saying "too big". 300 sits above what real files do -
     * text runs about ten to one, and even a file of nothing but repeated lines stays in
     * the low hundreds - and below the ceiling of the format itself, since deflate cannot
     * pass roughly a thousand to one however hard it is pushed.
     */
    val maxCompressionRatio: Int = 300,
    /**
     * How much must come out before the ratio is judged at all.
     *
     * A ratio alone would condemn an ordinary file: a log of repeated lines can compress
     * three hundred times over and still be somebody's work. Waiting until this much has
     * come out means the rule only ever speaks about archives that would actually fill
     * the phone, and never about a small one that merely packs well.
     */
    val ratioFloorBytes: Long = 64L * 1024 * 1024,
)

/** Why an archive could not be read, written or taken apart. */
enum class ArchiveProblem {
    /** More entries than the app will open. */
    TOO_MANY_ENTRIES,

    /** More bytes once opened than the app will take out. */
    TOO_MUCH_UNCOMPRESSED,

    /** One entry bigger than the app will take out. */
    ENTRY_TOO_LARGE,

    /** The entries add up to more than the size limit. */
    EXPANDS_TOO_FAR,

    /** The phone had no room for the working copy. */
    NO_ROOM_TO_OPEN,

    /** The phone had no room to write the archive. */
    NO_ROOM_TO_BUILD,

    /** An entry could not be written out. */
    ENTRY_UNWRITABLE,

    /** The archive wants a password. */
    NEEDS_PASSWORD,

    /** The password given does not open it. */
    WRONG_PASSWORD,

    /** A ZIP that will not open and does not look protected. */
    DAMAGED_ZIP,

    /** A 7z that will not open and does not look protected. */
    DAMAGED_SEVEN_Z,

    /**
     * An entry whose path would land outside the folder being extracted into.
     *
     * This is the Zip Slip case. It is not a warning and it is not a skipped entry: he
     * decided that a file which tries it is cancelled whole and named dangerous and
     * untrusted, with no way to carry on anyway.
     */
    UNSAFE_ENTRY,

    /** An archive that grows far past what the bytes in it could hold, which is a bomb. */
    BOMB,

    /**
     * An entry that is a link, a pipe or a device rather than a file or a folder.
     *
     * A link is the quiet way out of the target folder: it sits inside, and what is written
     * through it lands wherever it points. It is refused for the same reason a ".." path is.
     */
    UNSAFE_ENTRY_TYPE,

    /** A part of a split archive is not there, so none of it can be taken out. */
    MISSING_PART,

    /** There was nothing to compare the new archive against, so it was not checked. */
    NOTHING_TO_CHECK,

    /** The archive read back holding something other than what went into it. */
    CHECK_FOUND_DIFFERENT,
}

/**
 * An archive that could not be read, written or taken apart.
 *
 * [problem] is the useful part and the one a screen words, in the language that is on; [limit]
 * carries the number the sentence needs. The message stays for the log, where English is fine.
 */
class ArchiveException(
    val problem: ArchiveProblem,
    val limit: Long? = null,
    cause: Throwable? = null,
    /**
     * What had already happened when the extraction was refused.
     *
     * A refusal stops everything, but "nothing was extracted" and "these four landed and
     * the rest was never attempted" are different things to tell him, and only the report
     * can tell them apart. Null when the refusal came before anything was written.
     */
    val partial: ZipExtractReport? = null,
) : Exception(problem.name, cause)

/**
 * Where extracted entries are written. Kept free of Android so it is testable.
 *
 * An entry is written before it is known to be whole: the stream can fail, the archive can
 * be refused halfway through it, or the app can be killed. He asked for the rule that
 * answers this - write to a temporary name and only rename it when it is complete - so the
 * extractor says which of the two happened and a sink that can stage honours it. A sink
 * that does not override the two methods keeps the old behaviour of writing straight to
 * the name, which is why they have defaults rather than being required.
 */
interface ZipSink {
    fun createDirectory(path: String)

    /**
     * Returns a stream for [path]; the caller closes it. Parents must exist.
     *
     * A sink that stages writes to a temporary name here and does nothing at [path] until
     * [commitEntry] is called.
     */
    fun openEntry(path: String): OutputStream

    /** The entry at [path] is whole: make it appear under that name. */
    fun commitEntry(path: String) {}

    /** The entry at [path] will not be finished: leave nothing behind for it. */
    fun discardEntry(path: String) {}
}

/** One thing to put into a new archive. */
interface ZipSource {
    val path: String

    /**
     * How big the thing is, when the place it comes from knows.
     *
     * ZIP and 7z stream an entry and never need this. tar does: its header carries the
     * length before the first byte of content, so a source that cannot answer is copied to
     * a temporary file and measured there.
     */
    val size: Long? get() = null

    fun open(): InputStream
}

data class ZipExtractReport(
    val extracted: List<String>,
    val skipped: List<String>,
    val failed: Map<String, String>,
    /**
     * Entries the extraction never reached.
     *
     * Kept apart from [failed], which means "this one was tried and did not come out", and
     * from [unverified], which means "this one was written and then could not be checked".
     * Three different answers, because they call for three different things from him.
     */
    val notAttempted: List<String> = emptyList(),
    /** Entries that were written but could not be read back afterwards. */
    val unverified: List<String> = emptyList(),
) {
    val isFullSuccess: Boolean
        get() = failed.isEmpty() && extracted.isNotEmpty()

    /** Whether the archive held nothing to take out at all. */
    val isEmpty: Boolean
        get() = extracted.isEmpty() && failed.isEmpty()
}
