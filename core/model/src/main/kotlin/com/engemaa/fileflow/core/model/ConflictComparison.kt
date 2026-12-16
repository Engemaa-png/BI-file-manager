package com.engemaa.fileflow.core.model

/**
 * One side of a name that is taken: the file coming in, or the one already there.
 *
 * Everything here is a fact the app has or does not have. A missing checksum is not a zero
 * and must never be read as one, because the whole point of this is to tell him whether the
 * two files are the same before he decides what to do with one of them.
 */
data class ClashSide(
    val name: String,
    val size: Long?,
    val modifiedAt: Long?,
    /** SHA-256 of the contents, or null when it was not worked out. */
    val sha256: String? = null,
)

/** What the app can say about two files that want the same name. */
enum class ClashVerdict {
    /** Same size and same SHA-256: the same file, twice. */
    IDENTICAL,

    /** The contents were compared and differ. */
    DIFFERENT,

    /** Same size, but the contents were never compared. */
    SAME_SIZE_UNCHECKED,

    /** Different sizes, so different files whatever the contents are. */
    DIFFERENT_SIZE,

    /** Too little is known to say anything. */
    UNKNOWN,
}

/**
 * The answer to "are these the same file?".
 *
 * It holds the facts and the verdict and no words: the sentence he reads is written by the
 * screen, in the language the app is speaking. A rule that wrote its own English would put
 * that English on a screen in Arabic.
 */
data class ClashComparison(
    val incoming: ClashSide,
    val existing: ClashSide,
    val verdict: ClashVerdict,
)

/** Comparing a file that is coming in with the one already holding its name. */
object ConflictRules {

    fun compare(incoming: ClashSide, existing: ClashSide): ClashComparison {
        val verdict = when {
            incoming.sha256 != null && existing.sha256 != null ->
                if (incoming.sha256.equals(existing.sha256, ignoreCase = true)) {
                    ClashVerdict.IDENTICAL
                } else {
                    ClashVerdict.DIFFERENT
                }

            incoming.size != null && existing.size != null && incoming.size != existing.size ->
                ClashVerdict.DIFFERENT_SIZE

            incoming.size != null && existing.size != null -> ClashVerdict.SAME_SIZE_UNCHECKED

            else -> ClashVerdict.UNKNOWN
        }

        return ClashComparison(incoming = incoming, existing = existing, verdict = verdict)
    }

}
