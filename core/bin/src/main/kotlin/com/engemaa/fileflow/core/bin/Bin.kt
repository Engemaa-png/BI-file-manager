package com.engemaa.fileflow.core.bin

/**
 * The recycle bin: what it keeps, for how long, and in what form.
 *
 * Kept free of Android so the decisions can be tested: the store that holds the
 * files and the screen that shows them are elsewhere, and both ask this module
 * what to do rather than deciding for themselves.
 */

/** What put an item in the bin, which is what the policy's switches are about. */
enum class BinTrigger {
    /** The delete action. */
    DELETE,

    /** A cut that took the file out of its folder. */
    CUT,

    /** The app itself replaced the file's contents. */
    EDIT,
}

/** How an item is held in the bin. */
enum class BinStorage {
    /** Deflated on the way in, because it came out smaller. */
    COMPRESSED,

    /** Kept as it was: either the kind does not shrink or compressing made it bigger. */
    STORED,

    /**
     * Not held at all: a note saying where the file went.
     *
     * A move and a rename leave the file on the device, only somewhere else, and
     * copying it into the bin would double the space it takes for no gain. The
     * bin keeps a pointer instead, and a restore copies it back from where it is
     * now. If it has moved again or gone, the row says so rather than offering a
     * restore that cannot work.
     */
    REFERENCE,
}

enum class BinKind { FILE, DIRECTORY }

/** One item in the bin. */
data class BinItem(
    val id: String,
    val name: String,
    val originalFolderId: String,
    val originalPath: String,
    val kind: BinKind,
    val deletedAt: Long,
    /** Size of the item as it was before it went in. */
    val originalBytes: Long,
    /** Size it takes in the bin now. */
    val storedBytes: Long,
    val storage: BinStorage,
    val trigger: BinTrigger,
    /** For a reference: the provider the file lives in now. */
    val referenceProviderId: String? = null,
    /** For a reference: the file's id there, which is how it is found again. */
    val referenceFileId: String? = null,
    /** For a reference: the path it was seen at when the note was made. */
    val referencePath: String? = null,
) {
    val isReference: Boolean get() = storage == BinStorage.REFERENCE
    /** Bytes the bin is holding that the user would get back by emptying it. */
    val heldBytes: Long get() = storedBytes
}

/**
 * What the user has chosen. The period starts at a week and the two switches
 * start off; the answers on what a cut and an edit should do are still open, so
 * both stay off until they are set, which is the choice that cannot lose a file
 * the user expected to still be there.
 *
 * The bin itself starts off as well, and for a plain reason: until its screen
 * exists, a file in the bin cannot be seen or got back, and a delete that fills
 * storage with files nobody can reach is worse than a delete. The wiring is in
 * place and tested; the default flips when the bin can be opened.
 */
data class BinPolicy(
    val enabled: Boolean = false,
    val retentionDays: Int = 7,
    val cutCountsAsDelete: Boolean = false,
    val editCountsAsDelete: Boolean = false,
) {
    init {
        require(retentionDays >= 0) { "A retention period cannot be negative." }
    }

    val retentionMillis: Long get() = retentionDays.toLong() * MILLIS_PER_DAY

    /** Whether work of this kind should go to the bin rather than straight out. */
    fun keeps(trigger: BinTrigger): Boolean = when (trigger) {
        BinTrigger.DELETE -> enabled
        BinTrigger.CUT -> enabled && cutCountsAsDelete
        BinTrigger.EDIT -> enabled && editCountsAsDelete
    }

    companion object {
        const val MILLIS_PER_DAY: Long = 24L * 60L * 60L * 1000L

        /** The periods the settings screen offers, in days. Zero means "until emptied". */
        val RETENTION_CHOICES: List<Int> = listOf(1, 3, 7, 14, 30, 0)
    }
}

/** The extension kinds that are already compressed, so deflating them is wasted work. */
object BinCompression {

    private val alreadyCompressed = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "avif",
        "mp4", "mkv", "mov", "webm", "avi", "3gp", "m4v",
        "mp3", "m4a", "aac", "ogg", "opus", "flac",
        "zip", "7z", "rar", "gz", "bz2", "xz", "zst", "apk", "aab", "jar", "epub",
        "pdf", "docx", "xlsx", "pptx", "odt", "ods", "odp",
    )

    /** Below this, the archive header costs more than the saving is worth. */
    const val SMALL_FILE_BYTES: Long = 4L * 1024L

    /**
     * Whether it is worth trying to compress this before it goes into the bin.
     *
     * A wrong yes only costs time and battery, and the result is thrown away if
     * it did not shrink, so this is deliberately willing to try on anything that
     * is not obviously already packed.
     */
    fun worthTrying(extension: String, sizeBytes: Long): Boolean {
        if (sizeBytes < SMALL_FILE_BYTES) return false
        return extension.lowercase() !in alreadyCompressed
    }

    /**
     * What was actually achieved. A compression that did not make the file
     * smaller is discarded: holding the original is both smaller and safer.
     */
    fun result(compressedBytes: Long, originalBytes: Long): BinStorage =
        if (compressedBytes in 1 until originalBytes) BinStorage.COMPRESSED else BinStorage.STORED

    /** One line for the row, saying what happened rather than implying a saving. */
    fun describe(item: BinItem): String = when (item.storage) {
        BinStorage.COMPRESSED -> "Stored compressed: " +
            bytes(item.originalBytes) + " to " + bytes(item.storedBytes)

        BinStorage.STORED -> "Stored as it was: this kind does not shrink"

        // A note holds no bytes, so there is no saving to describe.
        BinStorage.REFERENCE -> "Still on the device"
    }

    private fun bytes(value: Long): String = when {
        value >= 1024L * 1024L -> String.format("%.1f MB", value / (1024.0 * 1024.0))
        value >= 1024L -> String.format("%.0f KB", value / 1024.0)
        else -> value.toString() + " B"
    }
}

/**
 * What a row in the bin says, and whether it can be restored.
 *
 * A reference is only restorable while the file it points at is still there, so
 * the row has to be able to say "it is gone" instead of showing a button that
 * would fail.
 */
object BinRows {

    data class Row(val text: String, val canRestore: Boolean)

    fun describe(item: BinItem, fileStillThere: Boolean): Row = when {
        !item.isReference -> Row(
            text = item.name + " - " + BinCompression.describe(item),
            canRestore = true,
        )

        fileStillThere -> Row(
            text = item.name + " - still on the device at " +
                (item.referencePath ?: "the folder it was moved to"),
            canRestore = true,
        )

        else -> Row(
            text = item.name + " - no longer there: it has moved again or been deleted, " +
                "so there is nothing to put back",
            canRestore = false,
        )
    }
}

/** Which items are past the period the user set. */
object BinRetention {

    /** When this item leaves the bin, or null when the bin is kept until emptied. */
    fun expiryOf(item: BinItem, policy: BinPolicy): Long? {
        if (policy.retentionDays == 0) return null
        return item.deletedAt + policy.retentionMillis
    }

    /** The items that should go now. The rest stay. */
    fun expired(items: List<BinItem>, now: Long, policy: BinPolicy): List<BinItem> {
        if (policy.retentionDays == 0) return emptyList()
        return items.filter { item ->
            val expiry = expiryOf(item, policy)
            expiry != null && now >= expiry
        }
    }

    /** What the bin screen says above the list. */
    fun describe(items: List<BinItem>, policy: BinPolicy): String {
        if (items.isEmpty()) return "Nothing in the bin."
        val held = items.sumOf { it.heldBytes }
        val period = if (policy.retentionDays == 0) {
            "kept until you empty it"
        } else {
            "kept for " + policy.retentionDays +
                if (policy.retentionDays == 1) " day" else " days"
        }
        val count = items.size.toString() + if (items.size == 1) " item" else " items"
        return count + ", " + bytes(held) + ", " + period + "."
    }

    private fun bytes(value: Long): String = when {
        value >= 1024L * 1024L * 1024L -> String.format("%.1f GB", value / (1024.0 * 1024.0 * 1024.0))
        value >= 1024L * 1024L -> String.format("%.1f MB", value / (1024.0 * 1024.0))
        value >= 1024L -> String.format("%.0f KB", value / 1024.0)
        else -> value.toString() + " B"
    }
}
