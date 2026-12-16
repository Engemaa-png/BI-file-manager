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
 * [sentence] is what the two files are, in one line, and [advice] is what that means for the
 * decision in front of him. They are kept apart because the facts stay true whatever he
 * chooses: the app says what it knows, and says plainly when it does not know.
 */
data class ClashComparison(
    val incoming: ClashSide,
    val existing: ClashSide,
    val verdict: ClashVerdict,
    val sentence: String,
    val advice: String,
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

        return ClashComparison(
            incoming = incoming,
            existing = existing,
            verdict = verdict,
            sentence = sentenceFor(incoming, existing, verdict),
            advice = adviceFor(verdict),
        )
    }

    private fun sentenceFor(
        incoming: ClashSide,
        existing: ClashSide,
        verdict: ClashVerdict,
    ): String = when (verdict) {
        ClashVerdict.IDENTICAL ->
            "The same file: both are " + size(incoming.size) +
                " and their SHA-256 fingerprints match exactly."

        ClashVerdict.DIFFERENT ->
            "Different files with the same name: the fingerprints do not match."

        ClashVerdict.SAME_SIZE_UNCHECKED ->
            "Both are " + size(incoming.size) +
                ", but the contents were not compared."

        ClashVerdict.DIFFERENT_SIZE ->
            "Different files: " + size(incoming.size) + " coming in, " +
                size(existing.size) + " already here."

        ClashVerdict.UNKNOWN ->
            "Not enough is known about these two to say whether they are the same."
    }

    private fun adviceFor(verdict: ClashVerdict): String = when (verdict) {
        ClashVerdict.IDENTICAL ->
            "Nothing is lost by skipping the copy: what is here is the same file."

        ClashVerdict.DIFFERENT ->
            "Replacing deletes the copy that is here now. Keeping both gives the copy a number."

        ClashVerdict.SAME_SIZE_UNCHECKED ->
            "The sizes agree, so only the fingerprints would settle it."

        ClashVerdict.DIFFERENT_SIZE ->
            "Replacing deletes the copy that is here now. Keeping both gives the copy a number."

        ClashVerdict.UNKNOWN ->
            "Replacing deletes the copy that is here now. Keeping both gives the copy a number."
    }

    private fun size(bytes: Long?): String =
        if (bytes == null) "an unknown size" else formatSize(bytes)
}
