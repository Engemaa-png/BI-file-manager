package com.engemaa.fileflow.app.services

import android.content.Context
import com.engemaa.fileflow.app.data.SecretStore
import com.engemaa.fileflow.core.secret.SecretFile
import com.engemaa.fileflow.core.secret.SecretFolder
import com.engemaa.fileflow.core.secret.SecretGesture
import com.engemaa.fileflow.core.secret.SecretKeeper
import com.engemaa.fileflow.core.storage.StorageProvider
import com.engemaa.fileflow.feature.browser.ports.SecretBridge
import java.io.InputStream

/**
 * The secret folders over the phone's own storage.
 *
 * Hiding copies the bytes into the app's private files directory; revealing writes them back
 * through the provider, making the folders on the way if they have gone. Nothing is
 * encrypted, and nothing here says otherwise.
 */
class ProviderSecretBridge(
    context: Context,
    private val provider: StorageProvider,
) : SecretBridge {

    private val store = SecretStore(context.applicationContext)
    private val keeper = SecretKeeper(index = store, payloads = store)

    override fun folders(): List<SecretFolder> = keeper.folders()

    override fun atPath(path: String): SecretFolder? = keeper.atPath(path)

    override suspend fun hide(
        name: String,
        originalPath: String,
        originalName: String,
        passphrase: String,
        gesture: SecretGesture,
        tapFileName: String?,
        files: List<SecretFile>,
        open: (SecretFile) -> InputStream,
    ): SecretFolder? = keeper.hide(
        name = name,
        originalPath = originalPath,
        originalName = originalName,
        passphrase = passphrase,
        gesture = gesture,
        tapFileName = tapFileName,
        files = files,
        open = open,
    )

    override fun opens(id: String, passphrase: String): Boolean = keeper.opens(id, passphrase)

    override fun contents(id: String): List<SecretFile> = keeper.contents(id)

    override fun forget(id: String): Boolean = keeper.forget(id)

    override suspend fun reveal(id: String): Int {
        val folder = keeper.folder(id) ?: return 0
        val files = keeper.contents(id)
        var done = 0
        files.forEach { file ->
            val path = folder.originalPath.trimEnd('/') + "/" + file.path
            val parent = ensureFolder(path.substringBeforeLast('/', ""))
            val wrote = if (parent == null) {
                false
            } else {
                try {
                    provider.openWrite(parent, path.substringAfterLast('/')).use { output ->
                        keeper.read(id, file.path).use { input -> input.copyTo(output) }
                    }
                    true
                } catch (error: Exception) {
                    false
                }
            }
            if (wrote) done++
        }
        // Only a reveal that put everything back lets the folder go: one that failed halfway
        // keeps what is left, rather than losing the files it could not write.
        if (done == files.size && files.isNotEmpty()) keeper.forget(id)
        return done
    }

    /**
     * Makes sure a folder path exists, and gives back the id to write into.
     *
     * The folders on the way are made when they have gone: a reveal should not fail because
     * the folder the files came from was removed while they were hidden.
     */
    private suspend fun ensureFolder(path: String): String? {
        if (path.isEmpty()) return null
        if (provider.get(path) != null) return path
        // Walk from the top, making what is missing, so the ids stay the provider's own.
        val parts = path.split('/').filter { it.isNotEmpty() }
        var current = if (path.startsWith("/")) "/" else parts.first()
        if (provider.get(current) == null && current != "/") return null
        val rest = if (path.startsWith("/")) parts.drop(1) else parts.drop(1)
        rest.forEach { part ->
            val next = if (current == "/") "/$part" else "$current/$part"
            val found = provider.get(next)
            current = if (found != null) {
                next
            } else {
                try {
                    provider.createDirectory(current, part).id
                } catch (error: Exception) {
                    return null
                }
            }
        }
        return current
    }
}
