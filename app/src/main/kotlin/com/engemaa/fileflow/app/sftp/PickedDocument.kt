package com.engemaa.fileflow.app.sftp

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream

/**
 * One file the user picked with the system file picker, shown as a place with
 * exactly that file in it.
 *
 * The picker hands back a single document, not a folder, so this is what lets a
 * picked file travel through the same transfer code as everything else: the
 * same clash rule, the same progress, the same result sheet.
 */
class PickedDocument(
    private val context: Context,
    private val uri: Uri,
) : StorageProvider {

    override val providerId: String = PROVIDER_ID

    /**
     * What the picked file is called, as the picker reported it - made safe
     * to use as a name on the server. A display name is another app's text:
     * it can be empty, and it can hold slashes that would write the upload
     * into a different folder than the one being looked at.
     */
    val name: String = safeName(readName())

    /**
     * How big it is, when the picker says so. A size of nothing or less is
     * the picker not knowing, and is kept as not knowing: a transfer judged
     * against a made-up size would delete a good upload as a short copy.
     */
    val size: Long? = readSize()?.takeIf { it > 0L }

    val entry: StorageFile = StorageFile(
        id = uri.toString(),
        name = name,
        parentId = null,
        isDirectory = false,
        size = size,
        modifiedAt = null,
        mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull(),
        providerId = PROVIDER_ID,
    )

    override suspend fun capabilities(fileId: String?): ProviderCapabilities =
        ProviderCapabilities(
            canRead = true,
            canWrite = false,
            canCreateDirectory = false,
            canRename = false,
            canDelete = false,
            canSearch = false,
            supportsStreaming = true,
        )

    override suspend fun list(parentId: String): List<StorageFile> = listOf(entry)

    override suspend fun get(fileId: String): StorageFile? = entry.takeIf { it.id == fileId }

    override suspend fun createDirectory(parentId: String, name: String): StorageFile =
        throw unsupported()

    override suspend fun rename(fileId: String, newName: String): StorageFile =
        throw unsupported()

    override suspend fun delete(fileId: String) {
        throw unsupported()
    }

    override suspend fun openRead(fileId: String): InputStream {
        // Only the picked file is here; asking for anything else is a mistake
        // upstream, and answering with this file would upload it under a
        // name it was never picked for.
        if (fileId != entry.id) {
            throw StorageException(
                StorageErrorKind.NOT_FOUND,
                "That is not the file that was picked.",
            )
        }
        return try {
            context.contentResolver.openInputStream(uri)
        } catch (error: FileNotFoundException) {
            throw StorageException(
                StorageErrorKind.NOT_FOUND,
                "The file that was picked is no longer there.",
                error,
            )
        } catch (error: SecurityException) {
            throw StorageException(
                StorageErrorKind.PERMISSION_DENIED,
                "The phone would not open the file that was picked.",
                error,
            )
        } ?: throw StorageException(
            StorageErrorKind.NOT_FOUND,
            "The phone would not open the file that was picked.",
        )
    }

    override suspend fun openWrite(parentId: String, name: String, mimeType: String?): OutputStream =
        throw unsupported()

    private fun unsupported() = StorageException(
        StorageErrorKind.NOT_SUPPORTED,
        "A picked file is only read from here.",
    )

    private fun readName(): String? = query { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
    }

    private fun readSize(): Long? = query { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.SIZE)
        if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) {
            cursor.getLong(index)
        } else {
            null
        }
    }

    private fun <T> query(read: (android.database.Cursor) -> T?): T? = runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use(read)
    }.getOrNull()

    companion object {
        const val PROVIDER_ID = "phone-pick"

        /**
         * A display name as one file name: the last segment of whatever path
         * it arrived as, or a plain fallback when nothing usable is left.
         */
        internal fun safeName(reported: String?): String {
            val last = reported.orEmpty().replace('\\', '/').substringAfterLast('/')
            return if (SftpPaths.isValidName(last)) last else "upload"
        }
    }
}
