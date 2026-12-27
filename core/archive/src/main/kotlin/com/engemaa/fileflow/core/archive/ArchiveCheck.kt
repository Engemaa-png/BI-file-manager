package com.engemaa.fileflow.core.archive

/**
 * What the test of a newly made archive found.
 *
 * He asked for the archive to be tested after it is built, and for the originals to be
 * offered for deletion only when that test says everything is fine. The test therefore has
 * three outcomes and not two: it passed, it failed, or it could not run at all - no room to
 * open the archive, a read error, a password that was not kept. A test that did not run
 * knows nothing, and knowing nothing is never the same as passing, so the delete stays shut.
 */
sealed interface ArchiveCheckResult {

    /** Every entry the archive should hold was read back. */
    data object Passed : ArchiveCheckResult

    /** The archive did not read back the way it was written. */
    data class Failed(val problem: ArchiveProblem) : ArchiveCheckResult

    /**
     * The test could not be run, so nothing about the archive is known.
     *
     * [problem] says why it could not run, so the line he reads is about the real reason
     * rather than a shrug.
     */
    data class CouldNotCheck(val problem: ArchiveProblem) : ArchiveCheckResult
}

object ArchiveCheck {

    /**
     * Whether the originals may be deleted after building [result].
     *
     * Only a pass allows it. A failure and a test that never ran both leave his files where
     * they are, because the archive is the copy he was going to keep.
     */
    fun originalsMayBeDeleted(result: ArchiveCheckResult): Boolean =
        result is ArchiveCheckResult.Passed

    /**
     * The verdict from reading the archive back and comparing it with what went in.
     *
     * Only names are compared, in order: a size would have to be re-read out of every entry
     * and the names are what a truncated or half-written archive loses first.
     */
    fun compare(expected: List<ZipEntryInfo>, found: List<ZipEntryInfo>): ArchiveCheckResult {
        if (expected.isEmpty()) {
            return ArchiveCheckResult.CouldNotCheck(ArchiveProblem.NOTHING_TO_CHECK)
        }
        if (expected.size != found.size) {
            return ArchiveCheckResult.Failed(ArchiveProblem.CHECK_FOUND_DIFFERENT)
        }
        val same = expected.map { it.path } == found.map { it.path }
        return if (same) {
            ArchiveCheckResult.Passed
        } else {
            ArchiveCheckResult.Failed(ArchiveProblem.CHECK_FOUND_DIFFERENT)
        }
    }

    /** The verdict from a failure while reading the archive back. */
    fun fromError(error: Throwable): ArchiveCheckResult {
        val problem = (error as? ArchiveException)?.problem
            ?: ArchiveProblem.CHECK_FOUND_DIFFERENT
        // Running out of room is not the archive being wrong: nothing was learned about it.
        val couldNotRun = problem == ArchiveProblem.NO_ROOM_TO_OPEN ||
            problem == ArchiveProblem.NO_ROOM_TO_BUILD
        return if (couldNotRun) {
            ArchiveCheckResult.CouldNotCheck(problem)
        } else {
            ArchiveCheckResult.Failed(problem)
        }
    }
}
