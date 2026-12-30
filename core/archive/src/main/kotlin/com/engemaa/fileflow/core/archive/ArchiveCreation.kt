package com.engemaa.fileflow.core.archive

/**
 * How hard a new archive is packed.
 *
 * Four steps, named the way he wrote them. Store writes the bytes as they are, which is the
 * right answer for anything already compressed; the three after it trade time and battery
 * for size.
 */
enum class CompressionLevel(
    val label: String,
    /**
     * What deflate should be asked for, on the scale the format uses: 0 stores the bytes as
     * they are, 9 works hardest. Storing is done this way rather than by writing a STORED
     * entry, because a deflate stream at level 0 is the same "no compression" without the
     * size and checksum a STORED entry needs before its first byte.
     */
    val deflaterLevel: Int,
) {
    STORE("Store", 0),
    FAST("Fast", 1),
    NORMAL("Normal", 6),
    MAXIMUM("Maximum", 9),
}

/**
 * What happens when an extraction passes the size limit he set for it.
 *
 * He asked for this to be his choice and to be remembered: stopping outright is the safe
 * default, and asking is for someone who would rather decide at the moment the limit is
 * reached than be told no.
 */
enum class LimitBehaviour {
    STOP,
    ASK,
}

/**
 * What happens to a single file that is bigger than the limit all by itself.
 *
 * This is a different question from [LimitBehaviour], which is about everything that has come
 * out so far added together. Somebody who sets 100 MB often means "no single file over 100 MB"
 * rather than "no more than 100 MB in total", and until now the app could only answer the second.
 * Stopping is the default because it is what happened before this setting existed; skipping is
 * for the person who would rather have the rest of the archive than nothing.
 */
enum class OversizedFile {
    STOP,
    SKIP,
}

/**
 * The answers the creation screen starts with.
 *
 * He asked not to choose the same things every time: the format, the level, whether what
 * goes in is wrapped in a folder, the split size and the exceptions are kept here, and the
 * screen opens with them already chosen. Anything he changes on the screen changes it for
 * that one archive only; the settings page is where a new starting point is set.
 *
 * The password is deliberately not here. He asked for it among the defaults and also set
 * the rule that a password is never stored and never logged, and the rule wins: a password
 * in a preferences file is a plaintext secret on the disk. The box stays empty and the
 * screen says why.
 */
data class ArchiveDefaults(
    /** The format a new archive is made in. */
    val type: ArchiveType = ArchiveType.ZIP,
    /** How hard it is packed. */
    val level: CompressionLevel = CompressionLevel.NORMAL,
    /** Whether what goes in sits inside a folder named after the archive. */
    val wrapInFolder: Boolean = true,
    /** The size of each part, or null when the archive is one file. */
    val splitBytes: Long? = null,
    /** Names that never go in, such as `*.tmp`. */
    val exceptions: List<String> = emptyList(),
    /**
     * Whether pictures and videos are stored rather than deflated.
     *
     * They are already compressed, so deflating them again costs time and battery and
     * saves almost nothing; he asked for the app to know that by itself.
     */
    val storeAlreadyCompressed: Boolean = true,
    /** The name a new archive starts with, or empty to take the folder's own name. */
    val name: String = "",
) {

    /**
     * The exceptions as they should be kept: trimmed, without blanks, without repeats.
     *
     * They are typed by hand or picked from the list, so the same pattern can arrive twice
     * and with a space after it. Nothing else is done to them: `*.tmp` is a pattern and not
     * a path, and rewriting it would be inventing a rule he did not ask for.
     */
    fun cleanExceptions(): ArchiveDefaults = copy(
        exceptions = exceptions
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct(),
    )
}
