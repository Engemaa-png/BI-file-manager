package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.archive.ArchiveConflictDefault
import com.engemaa.fileflow.app.read

/**
 * The two choices about folders around an archive.
 *
 * Compressing: whether what goes in is wrapped in a folder named after the
 * archive, which is what makes an archive open as one tidy folder, or goes in as
 * it is, which is what makes it open flat. Extracting: whether what comes out
 * lands inside a folder named after the archive, or straight into the folder he is
 * standing in. Both are his to set in Settings, under Archives.
 */
data class ArchiveOptions(
    val wrapOnCreate: Boolean = true,
    val wrapOnExtract: Boolean = true,
    /** What happens when two files would share one name inside an archive. */
    val conflictDefault: ArchiveConflictDefault = ArchiveConflictDefault.ASK,
)

/** Where the two choices live. The app supplies a store; the browser only reads. */
interface ArchiveOptionsRepository {
    fun read(): ArchiveOptions

    fun write(options: ArchiveOptions)
}
