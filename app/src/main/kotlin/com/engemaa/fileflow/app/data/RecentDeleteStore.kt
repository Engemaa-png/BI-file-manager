package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageProvider
import java.io.File
import org.json.JSONObject

/**
 * A delete that was only just made, kept for five minutes so it can be taken back.
 *
 * With the bin off a delete used to be the end of the file. This holds a copy of what was
 * deleted, inside the app's own storage, for five minutes: history offers the undo for that
 * long and then the bytes are dropped. The file leaves its folder at once, because that is
 * what a delete is; what this keeps is a way back, not the file in place.
 *
 * Nothing here is encrypted, and the screen says the copy lives with the app rather than
 * pretending it is a bin.
 */
class RecentDeleteStore(context: Context) {

    // Held as a property, so the folder can be worked out each time it is asked for rather
    // than only where the class was built.
    private val appContext = context.applicationContext

    private val root: File
        get() = File(appContext.filesDir, DIRECTORY).apply { mkdirs() }

    /** Where one held delete lives: its own folder, with what it needs to be put back. */
    private fun home(holdId: String): File = File(root, holdId)

    /**
     * Copies [file] into the holding area and gives back the id the undo needs.
     *
     * Null means it could not be kept: a file that cannot be read, or a folder too large for
     * the space there is. The caller deletes anyway and says the undo is not offered, which
     * is true.
     */
    suspend fun hold(
        provider: StorageProvider,
        file: StorageFile,
        parentId: String,
        parentName: String,
        now: Long = System.currentTimeMillis(),
    ): String? {
        val id = "held-" + java.util.UUID.randomUUID().toString().take(12)
        val into = home(id)
        return try {
            if (file.isDirectory) {
                copyFolder(provider, file, into)
            } else {
                into.mkdirs()
                provider.openRead(file.id).use { input ->
                    File(into, "content").outputStream().use { output -> input.copyTo(output) }
                }
            }
            val meta = JSONObject()
                .put("providerId", file.providerId)
                .put("parentId", parentId)
                .put("parentName", parentName)
                .put("name", file.name)
                .put("isDirectory", file.isDirectory)
                .put("heldAt", now)
                .put("expiresAt", now + KEEP_MILLIS)
            File(into, META).writeText(meta.toString())
            id
        } catch (error: Exception) {
            // Half a copy is not a copy: what landed is dropped rather than offered as a way
            // back to something incomplete.
            into.deleteRecursively()
            null
        }
    }

    /** What a held delete needs to be put back: the folder it was in, and its name. */
    fun meta(holdId: String): HeldMeta? {
        val file = File(home(holdId), META)
        if (!file.isFile) return null
        return try {
            val json = JSONObject(file.readText())
            HeldMeta(
                providerId = json.optString("providerId"),
                parentId = json.optString("parentId"),
                parentName = json.optString("parentName"),
                name = json.optString("name"),
                isDirectory = json.optBoolean("isDirectory"),
                expiresAt = json.optLong("expiresAt"),
            )
        } catch (error: Exception) {
            null
        }
    }

    /**
     * Puts one held delete back where it came from.
     *
     * True only when everything went back: a partial restore keeps the rest held rather than
     * dropping what it could not write.
     */
    suspend fun restore(provider: StorageProvider, holdId: String): Boolean {
        val meta = meta(holdId) ?: return false
        val into = home(holdId)
        val landed = try {
            if (meta.isDirectory) {
                restoreFolder(provider, into, meta.parentId, meta.name)
            } else {
                File(into, "content").inputStream().use { input ->
                    provider.openWrite(meta.parentId, meta.name).use { output ->
                        input.copyTo(output)
                    }
                }
                true
            }
        } catch (error: Exception) {
            false
        }
        if (landed) drop(holdId)
        return landed
    }

    fun drop(holdId: String) {
        home(holdId).deleteRecursively()
    }

    /** Drops every held delete whose five minutes are up. */
    fun purge(now: Long = System.currentTimeMillis()) {
        root.listFiles()?.forEach { folder ->
            val meta = meta(folder.name) ?: return@forEach
            if (now >= meta.expiresAt) folder.deleteRecursively()
        }
    }

    private suspend fun copyFolder(provider: StorageProvider, folder: StorageFile, into: File) {
        into.mkdirs()
        provider.list(folder.id).forEach { child ->
            if (child.isDirectory) {
                copyFolder(provider, child, File(into, child.name))
            } else {
                File(into, child.name).outputStream().use { output ->
                    provider.openRead(child.id).use { input -> input.copyTo(output) }
                }
            }
        }
    }

    private suspend fun restoreFolder(
        provider: StorageProvider,
        from: File,
        parentId: String,
        name: String,
    ): Boolean {
        val made = try {
            provider.createDirectory(parentId, name).id
        } catch (error: Exception) {
            return false
        }
        var ok = true
        from.listFiles()?.forEach { child ->
            if (child.name == META) return@forEach
            if (child.isDirectory) {
                ok = restoreFolder(provider, child, made, child.name) && ok
            } else {
                try {
                    child.inputStream().use { input ->
                        provider.openWrite(made, child.name).use { output -> input.copyTo(output) }
                    }
                } catch (error: Exception) {
                    ok = false
                }
            }
        }
        return ok
    }

    /** What a held delete needs to be put back. */
    data class HeldMeta(
        val providerId: String,
        val parentId: String,
        val parentName: String,
        val name: String,
        val isDirectory: Boolean,
        val expiresAt: Long,
    )

    companion object {
        /** How long a delete can be taken back, which is what the history row promises. */
        const val KEEP_MILLIS: Long = 5 * 60 * 1000L

        private const val DIRECTORY = "recent-deletes"
        private const val META = "held.json"
    }
}
