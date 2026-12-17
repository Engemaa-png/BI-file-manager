package com.engemaa.fileflow.app.services

import com.engemaa.fileflow.core.bin.BinItem
import com.engemaa.fileflow.core.bin.BinKeeper
import com.engemaa.fileflow.core.bin.BinKind
import com.engemaa.fileflow.core.bin.BinOutcome
import com.engemaa.fileflow.core.bin.BinPolicy
import com.engemaa.fileflow.core.bin.BinTrigger
import com.engemaa.fileflow.core.archive.ZipCreator
import com.engemaa.fileflow.core.archive.ZipExtractor
import com.engemaa.fileflow.core.storage.android.ProviderZipSink
import com.engemaa.fileflow.core.storage.android.collectZipSources
import com.engemaa.fileflow.core.model.FileNames
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageProvider
import com.engemaa.fileflow.feature.browser.ports.BinBridge
import com.engemaa.fileflow.feature.browser.ports.BinBridge.BinKeep
import java.io.File
import com.engemaa.fileflow.core.bin.BinSummary
import com.engemaa.fileflow.app.data.BinPolicyStore
import com.engemaa.fileflow.app.data.BinStore

/**
 * Connects the browser's delete to the bin.
 *
 * The bin's policy is read on every call rather than held once, so changing the
 * switch or the period in Settings takes effect on the next delete instead of
 * after a restart.
 *
 * A provider hands over a stream once, and the bin may need the content twice:
 * once through the deflating stream and, when that did not pay off, once plain.
 * The file is copied to a temporary file first so both reads are the same bytes,
 * and the copy is deleted whatever happens.
 */
class ProviderBinBridge(
    private val store: BinStore,
    private val policies: BinPolicyStore,
) : BinBridge {

    /**
     * The provider of the browser that is on screen. One browser is composed at a
     * time, and it hands its provider over when it appears, so the bin does not
     * have to be rebuilt when the user switches between storage and a folder.
     */
    private var provider: StorageProvider? = null

    fun attach(provider: StorageProvider) {
        this.provider = provider
    }

    fun policy(): BinPolicy = policies.read()

    /** Whether the bin has already introduced itself. */
    fun introSeen(): Boolean = policies.introSeen()

    fun markIntroSeen() = policies.markIntroSeen()

    /** Saves what the settings screen chose. */
    fun savePolicy(policy: BinPolicy) {
        policies.write(policy)
    }

    fun keeper(): BinKeeper = BinKeeper(index = store, payloads = store, policy = policies.read())

    override fun keeps(trigger: BinTrigger): Boolean = policies.read().keeps(trigger)

    override suspend fun keep(
        file: StorageFile,
        folderId: String,
        path: String,
        trigger: BinTrigger,
    ): BinKeep {
        val provider = this.provider ?: return BinKeep.FAILED
        // The settings are read here rather than by the caller, because a copy is
        // only worth making when the bin will keep it.
        if (!keeps(trigger)) return BinKeep.REFUSED
        val copy = try {
            File.createTempFile("catfe-bin-", if (file.isDirectory) ".zip" else ".tmp")
        } catch (error: Exception) {
            return BinKeep.FAILED
        }
        return try {
            if (file.isDirectory) {
                // A folder is held as one archive of its contents: the bin keeps
                // files, and a folder is only a shape around them. Restoring it
                // unpacks the archive into a new folder of the same name.
                copy.outputStream().use { output ->
                    ZipCreator().create(
                        output,
                        collectZipSources(provider, provider.list(file.id)),
                    )
                }
            } else {
                provider.openRead(file.id).use { input ->
                    copy.outputStream().use { output -> input.copyTo(output) }
                }
            }
            val outcome = keeper().keep(
                name = file.name,
                originalFolderId = folderId,
                originalPath = path,
                kind = if (file.isDirectory) BinKind.DIRECTORY else BinKind.FILE,
                originalBytes = copy.length(),
                trigger = trigger,
            ) { output -> copy.inputStream().use { input -> input.copyTo(output) } }
            when (outcome) {
                is BinOutcome.Kept -> BinKeep.KEPT
                is BinOutcome.NotKept -> BinKeep.REFUSED
            }
        } catch (error: Exception) {
            BinKeep.FAILED
        } finally {
            copy.delete()
        }
    }

    override suspend fun note(
        file: StorageFile,
        folderId: String,
        pathBefore: String,
        pathNow: String,
        trigger: BinTrigger,
    ): Boolean {
        val provider = this.provider ?: return false
        val outcome = runCatching {
            keeper().keepReference(
                name = file.name,
                originalFolderId = folderId,
                originalPath = pathBefore,
                kind = if (file.isDirectory) BinKind.DIRECTORY else BinKind.FILE,
                providerId = provider.providerId,
                fileId = file.id,
                pathNow = pathNow,
                trigger = trigger,
            )
        }.getOrNull()
        return outcome is BinOutcome.Kept
    }

    /** Everything held, newest first. */
    override suspend fun stillThere(item: BinItem): Boolean {
        if (!item.isReference) return true
        val provider = this.provider ?: return false
        val fileId = item.referenceFileId ?: return false
        return runCatching { provider.get(fileId) != null }.getOrDefault(false)
    }

    override fun items(): List<BinItem> = keeper().items()

    override fun facts(): BinSummary = keeper().facts()

    override suspend fun restore(id: String, intoFolderId: String): Boolean {
        val provider = this.provider ?: return false
        val item = keeper().items().firstOrNull { it.id == id } ?: return false
        val name = FileNames.uniqueName(item.name, provider.namesIn(intoFolderId))
        return try {
            if (item.kind == BinKind.DIRECTORY) {
                val created = provider.createDirectory(intoFolderId, name)
                keeper().restore(id) { input ->
                    ZipExtractor().extract(input, ProviderZipSink(provider, created.id))
                } ?: return false
            } else {
                provider.openWrite(intoFolderId, name, null).use { output ->
                    if (item.isReference) {
                        val fileId = item.referenceFileId ?: return false
                        provider.openRead(fileId).use { input -> input.copyTo(output) }
                    } else {
                        keeper().restore(id) { input -> input.copyTo(output) } ?: return false
                    }
                }
            }
            keeper().drop(id)
            true
        } catch (error: Exception) {
            false
        }
    }

    override fun empty(): Int = keeper().items().count { keeper().drop(it.id) }

    fun restore(id: String, writeTo: (java.io.InputStream) -> Unit): BinItem? =
        keeper().restore(id, writeTo)

    override fun drop(id: String): Boolean = keeper().drop(id)

    fun sweep(): List<String> {
        val gone = keeper().sweep()
        store.removeOrphans(store.all().map { it.id }.toSet())
        return gone
    }
}
