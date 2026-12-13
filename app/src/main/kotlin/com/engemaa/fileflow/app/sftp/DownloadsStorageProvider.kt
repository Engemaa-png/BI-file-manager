package com.engemaa.fileflow.app.sftp

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import java.io.FilterOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The phone's Downloads folder, as a place files can be written into without
 * asking for a folder every time.
 *
 * It goes through MediaStore, so it needs no storage permission of its own and
 * a half-written file stays invisible until it is finished: the entry is marked
 * pending and only becomes a real file when the writing closes.
 */
class DownloadsStorageProvider(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : StorageProvider {

    private val resolver = context.contentResolver

    override val providerId: String = PROVIDER_ID

    /** The folder id every call here is relative to; Downloads has one folder. */
    val folderId: String = FOLDER_ID

    override suspend fun capabilities(fileId: String?): ProviderCapabilities =
        ProviderCapabilities(
            canRead = true,
            canWrite = true,
            canCreateDirectory = false,
            canRename = false,
            canDelete = true,
            canSearch = false,
            supportsStreaming = true,
        )

    override suspend fun list(parentId: String): List<StorageFile> = withContext(ioDispatcher) {
        val found = mutableListOf<StorageFile>()
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.SIZE,
            MediaStore.Downloads.DATE_MODIFIED,
            MediaStore.Downloads.MIME_TYPE,
        )
        resolver.query(
            collection(),
            projection,
            null,
            null,
            MediaStore.Downloads.DATE_MODIFIED + " DESC",
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DATE_MODIFIED)
            val typeColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.MIME_TYPE)
            while (cursor.moveToNext()) {
                val id = ContentUris.withAppendedId(collection(), cursor.getLong(idColumn))
                found += StorageFile(
                    id = id.toString(),
                    name = cursor.getString(nameColumn) ?: "file",
                    parentId = FOLDER_ID,
                    isDirectory = false,
                    size = cursor.getLong(sizeColumn),
                    modifiedAt = cursor.getLong(dateColumn) * 1000L,
                    mimeType = cursor.getString(typeColumn),
                    providerId = PROVIDER_ID,
                )
            }
        }
        found
    }

    override suspend fun get(fileId: String): StorageFile? =
        list(FOLDER_ID).firstOrNull { it.id == fileId }

    override suspend fun createDirectory(parentId: String, name: String): StorageFile =
        throw unsupported()

    override suspend fun rename(fileId: String, newName: String): StorageFile =
        throw unsupported()

    override suspend fun delete(fileId: String) {
        withContext(ioDispatcher) {
            resolver.delete(Uri.parse(fileId), null, null)
        }
    }

    override suspend fun openRead(fileId: String): InputStream = withContext(ioDispatcher) {
        resolver.openInputStream(Uri.parse(fileId)) ?: throw StorageException(
            StorageErrorKind.NOT_FOUND,
            "That file is no longer in Downloads.",
        )
    }

    override suspend fun openWrite(
        parentId: String,
        name: String,
        mimeType: String?,
    ): OutputStream = withContext(ioDispatcher) {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mimeType ?: "application/octet-stream")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val target = resolver.insert(collection(), values) ?: throw StorageException(
            StorageErrorKind.PERMISSION_DENIED,
            "The phone would not let anything be written into Downloads.",
        )
        val stream = resolver.openOutputStream(target) ?: throw StorageException(
            StorageErrorKind.UNKNOWN,
            "The phone opened Downloads but would not take the file.",
        )
        object : FilterOutputStream(stream) {
            override fun close() {
                var writing: Throwable? = null
                try {
                    super.close()
                } catch (error: Throwable) {
                    writing = error
                }
                // Pending is what keeps a half-written file out of Downloads:
                // clearing it is the moment the file becomes real. If that cannot be
                // done the file never appears, so the copy did not happen and saying
                // otherwise would be a file he is told he has and cannot find.
                val finished = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                val cleared = runCatching { resolver.update(target, finished, null, null) }
                    .getOrNull()
                writing?.let { throw it }
                if (cleared == null || cleared < 1) {
                    throw java.io.IOException(
                        "The file was written but Downloads would not take it, so it " +
                            "was not kept.",
                    )
                }
            }
        }
    }

    private fun collection(): Uri = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    private fun unsupported() = StorageException(
        StorageErrorKind.NOT_SUPPORTED,
        "Downloads takes files, not folders.",
    )

    companion object {
        const val PROVIDER_ID = "phone-downloads"
        const val FOLDER_ID = "downloads"

        /** Whether this build of Android has a Downloads folder to write into this way. */
        fun available(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    }
}
