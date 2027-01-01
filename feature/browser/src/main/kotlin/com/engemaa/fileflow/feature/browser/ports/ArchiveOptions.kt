package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.archive.ArchiveCharset
import com.engemaa.fileflow.core.archive.ArchiveDefaults
import com.engemaa.fileflow.core.archive.ExistingNameChoice
import com.engemaa.fileflow.core.archive.LimitBehaviour
import com.engemaa.fileflow.core.archive.OversizedFile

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
    /**
     * What happens by itself when two things would share one name.
     *
     * The same four answers the extraction screen offers, because it is the same question: the
     * setting is where he says what should happen without being asked, and the screen is where
     * he answers for one archive.
     */
    val conflictDefault: ExistingNameChoice = ExistingNameChoice.ASK,
    /**
     * What an extraction does when it passes the size limit he set for it.
     *
     * Stopping is the default because it is the one that cannot surprise him: a limit he
     * wrote is a limit, and asking is there for the times he would rather decide on the spot.
     */
    val limitBehaviour: LimitBehaviour = LimitBehaviour.STOP,
    /**
     * What happens to one file that is bigger than the limit on its own.
     *
     * Kept apart from [limitBehaviour] because they are different questions: that one is the
     * running total, this one is a single file that would never fit however much room is left.
     */
    val oversizedFile: OversizedFile = OversizedFile.STOP,
    /**
     * Which character set an old ZIP's names are read in.
     *
     * A ZIP made before the UTF-8 flag existed does not say what its names are, so the app
     * has to be told. UTF-8 is right for everything modern, and this is the answer he reaches
     * for when an old archive opens as a row of question marks.
     */
    val zipCharset: ArchiveCharset = ArchiveCharset.UTF8,
    /**
     * What the creation screen opens with, so the same answers are not chosen again every
     * time. The password is not part of it: see [com.engemaa.fileflow.core.archive.ArchiveDefaults].
     */
    val defaults: ArchiveDefaults = ArchiveDefaults(),
)

/**
 * The answers he gave on the extraction screen, for this one extraction.
 *
 * Everything here is per-archive and nothing is remembered: the settings page holds the
 * starting answers, and these are what he chose for the archive in front of him.
 */
data class ArchiveExtractSetup(
    /** The folder the contents go into, or empty to extract straight into the current folder. */
    val folderName: String = "",
    /** How much may come out, or null for no limit. */
    val maxBytes: Long? = null,
    /** What happens to a name that is already in the folder. */
    val conflict: ExistingNameChoice = ExistingNameChoice.ASK,
    /**
     * The folder the contents land in, when he picked one that is not the one he is in.
     *
     * Null means here, which is what the screen says by itself and what every older caller
     * gets. The name travels with the id so the summary can say where it went without
     * looking it up again.
     */
    val destinationFolderId: String? = null,
    val destinationFolderName: String? = null,
    /**
     * What he answered for the names that were already there, by name.
     *
     * Empty until he has been asked. When it is not empty these answers win over [conflict],
     * which is how one question covers forty clashes without forty questions.
     */
    val answers: Map<String, ExistingNameChoice> = emptyMap(),
    /**
     * Whether the archive goes once everything in it has come out whole.
     *
     * His answer, set on the screen before the run: the after-the-fact question is gone, so
     * this is the only place the choice is made. It is carried with the other answers because
     * it belongs to this extraction, not to the settings.
     */
    val deleteArchiveAfter: Boolean = false,
)

/** Where the two choices live. The app supplies a store; the browser only reads. */
interface ArchiveOptionsRepository {
    fun read(): ArchiveOptions

    fun write(options: ArchiveOptions)
}
