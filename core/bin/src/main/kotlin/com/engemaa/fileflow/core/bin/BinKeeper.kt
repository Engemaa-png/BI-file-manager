package com.engemaa.fileflow.core.bin

import java.io.InputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream
import com.engemaa.fileflow.app.read

/**
 * Where the bin's index lives. The app keeps it in SQLite, the same way it keeps
 * the operation journal; tests keep it in a map.
 */
interface BinIndex {
    fun add(item: BinItem)

    fun all(): List<BinItem>

    /** Forgets one entry. The payload is the payload store's business. */
    fun removeEntry(id: String): Boolean
}

/**
 * Where the bin's files live. The app keeps them under the app's own storage,
 * which no other app can read and no permission can revoke; tests keep them in
 * memory.
 */
interface BinPayloads {

    /** Writes into a scratch place, so nothing half-written is ever an entry. */
    fun scratch(write: (OutputStream) -> Unit): BinScratch

    fun read(id: String): InputStream

    /** Deletes one payload file. The index is the index's business. */
    fun removePayload(id: String): Boolean
}

interface BinScratch {
    /** Bytes actually written, which is what the compression decision turns on. */
    val bytes: Long

    /** Keeps this as the payload of [id]. */
    fun keepAs(id: String)

    /** Throws the scratch copy away. */
    fun discard()
}

/** What happened when something was offered to the bin. */
sealed interface BinOutcome {
    data class Kept(val item: BinItem) : BinOutcome

    /** The policy said this kind of work does not go to the bin. */
    data object NotKept : BinOutcome
}

/**
 * Puts things in the bin, gives them back, and clears out what is past its
 * period.
 *
 * The compression decision is made on the real bytes: the content is written
 * through a deflating stream first, and that copy is kept only if it came out
 * smaller. Nothing here claims a saving it did not make.
 */
class BinKeeper(
    private val index: BinIndex,
    private val payloads: BinPayloads,
    private val policy: BinPolicy = BinPolicy(),
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { java.util.UUID.randomUUID().toString() },
) {

    fun policy(): BinPolicy = policy

    /**
     * Offers one file to the bin.
     *
     * [writeContent] is called up to twice: once through the deflating stream
     * and, when that did not pay off, once plain. The caller supplies it rather
     * than a stream because the source has to be read again, and a stream can
     * only be read once.
     */
    fun keep(
        name: String,
        originalFolderId: String,
        originalPath: String,
        kind: BinKind,
        originalBytes: Long,
        trigger: BinTrigger,
        writeContent: (OutputStream) -> Unit,
    ): BinOutcome {
        if (!policy.keeps(trigger)) return BinOutcome.NotKept

        val id = newId()
        val extension = name.substringAfterLast('.', "")
        val compressed = if (kind == BinKind.FILE && BinCompression.worthTrying(extension, originalBytes)) {
            val scratch = payloads.scratch { output ->
                DeflaterOutputStream(output, Deflater(Deflater.BEST_SPEED, true)).use { deflate ->
                    writeContent(deflate)
                }
            }
            if (BinCompression.result(scratch.bytes, originalBytes) == BinStorage.COMPRESSED) {
                scratch.keepAs(id)
                scratch.bytes
            } else {
                scratch.discard()
                null
            }
        } else {
            null
        }

        val stored = compressed ?: run {
            val scratch = payloads.scratch(writeContent)
            scratch.keepAs(id)
            scratch.bytes
        }

        val item = BinItem(
            id = id,
            name = name,
            originalFolderId = originalFolderId,
            originalPath = originalPath,
            kind = kind,
            deletedAt = now(),
            originalBytes = originalBytes,
            storedBytes = stored,
            storage = if (compressed != null) BinStorage.COMPRESSED else BinStorage.STORED,
            trigger = trigger,
        )
        index.add(item)
        return BinOutcome.Kept(item)
    }

    /**
     * Notes that a file was moved or renamed rather than removed.
     *
     * Nothing is copied: the file is still on the device, and a copy in the bin
     * would cost its size twice for the length of the period. The note says where
     * it is, so a restore can copy it back from there.
     */
    fun keepReference(
        name: String,
        originalFolderId: String,
        originalPath: String,
        kind: BinKind,
        providerId: String,
        fileId: String,
        pathNow: String,
        trigger: BinTrigger,
    ): BinOutcome {
        if (!policy.keeps(trigger)) return BinOutcome.NotKept
        val item = BinItem(
            id = newId(),
            name = name,
            originalFolderId = originalFolderId,
            originalPath = originalPath,
            kind = kind,
            deletedAt = now(),
            originalBytes = 0L,
            storedBytes = 0L,
            storage = BinStorage.REFERENCE,
            trigger = trigger,
            referenceProviderId = providerId,
            referenceFileId = fileId,
            referencePath = pathNow,
        )
        index.add(item)
        return BinOutcome.Kept(item)
    }

    /** Everything in the bin, newest first. */
    fun items(): List<BinItem> = index.all().sortedByDescending { it.deletedAt }

    /**
     * Writes one item's content back out. The caller decides where it lands, so
     * a restore can go to the folder the file came from or to the one on screen.
     */
    fun restore(id: String, writeTo: (InputStream) -> Unit): BinItem? {
        val item = index.all().firstOrNull { it.id == id } ?: return null
        // A reference holds no bytes: the app copies the file back from wherever
        // it lives now, which needs the provider rather than this module.
        if (item.isReference) return null
        payloads.read(id).use { raw ->
            if (item.storage == BinStorage.COMPRESSED) {
                // The payload was written as a raw deflate stream, without the
                // zlib wrapper, so the inflater has to be told that.
                InflaterInputStream(raw, Inflater(true)).use { inflated -> writeTo(inflated) }
            } else {
                writeTo(raw)
            }
        }
        return item
    }

    /** Drops one item for good, after it has been restored or when the user says so. */
    fun drop(id: String): Boolean {
        payloads.removePayload(id)
        return index.removeEntry(id)
    }

    /** Removes what is past its period, and says which ids went. */
    fun sweep(): List<String> {
        val expired = BinRetention.expired(index.all(), now(), policy)
        return expired.mapNotNull { item ->
            if (drop(item.id)) item.id else null
        }
    }

    /** What the line above the list says, as facts for the screen to word. */
    fun facts(): BinSummary = BinRetention.facts(items(), policy)
}
