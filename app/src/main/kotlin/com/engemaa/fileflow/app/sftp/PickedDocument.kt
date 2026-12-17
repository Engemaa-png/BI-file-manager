package com.engemaa.fileflow.app.sftp

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import java.io.InputStream
import java.io.OutputStream
import com.engemaa.fileflow.app.read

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

    /** What the picked file is called, as the picker reported it. */
    val name: String = readName() ?: "upload"

    /** How big it is, when the picker says so. */
    val size: Long? = readSize()

    val entry: StorageFile = StorageFile(
        id = uri.toString(),
        name = name,
        parentId = null,
        isDirectory = false,
        size = size,
        modifiedAt = null,
        mimeType = context.contentResolver.getType(uri),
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

    override suspend fun openRead(fileId: String): InputStream =
        context.contentResolver.openInputStream(uri) ?: throw StorageException(
            StorageErrorKind.NOT_FOUND,
            "The phone would not open the file that was picked.",
        )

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
    }
}
