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
import java.io.FileNotFoundException
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The phone's Downloads folder, as a place files can be written into without
 * asking for a folder every time.
 *
 * It goes through MediaStore, so it needs no storage permission of its own and
 * a half-written file stays invisible until it is finished: the entry is marked
 * pending and only becomes a real file when the writing closes cleanly. A
 * writing that fails or is stopped deletes its entry instead of publishing
 * the part that arrived under the finished file's name.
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
        // Pending entries are files still being written - this app's own
        // half-finished downloads among them - and are not files yet.
        resolver.query(
            collection(),
            projection,
            MediaStore.Downloads.IS_PENDING + " = 0",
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
                    name = cursor.getString(nameColumn)?.takeIf { it.isNotEmpty() } ?: "file",
                    parentId = FOLDER_ID,
                    isDirectory = false,
                    size = if (cursor.isNull(sizeColumn)) {
                        null
                    } else {
                        cursor.getLong(sizeColumn).takeIf { it >= 0L }
                    },
                    modifiedAt = if (cursor.isNull(dateColumn)) {
                        null
                    } else {
                        (cursor.getLong(dateColumn) * 1000L).takeIf { it > 0L }
                    },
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
            val uri = downloadsUri(fileId)
            val removed = try {
                resolver.delete(uri, null, null)
            } catch (error: SecurityException) {
                throw StorageException(
                    StorageErrorKind.PERMISSION_DENIED,
                    "The phone would not let that file be deleted from Downloads.",
                    error,
                )
            }
            // Deleting nothing is not a deletion: a caller replacing a file
            // has to know the old one is really gone.
            if (removed < 1) {
                throw StorageException(
                    StorageErrorKind.NOT_FOUND,
                    "That file is no longer in Downloads.",
                )
            }
        }
    }

    override suspend fun openRead(fileId: String): InputStream = withContext(ioDispatcher) {
        val uri = downloadsUri(fileId)
        try {
            resolver.openInputStream(uri)
        } catch (error: FileNotFoundException) {
            throw StorageException(
                StorageErrorKind.NOT_FOUND,
                "That file is no longer in Downloads.",
                error,
            )
        } catch (error: SecurityException) {
            throw StorageException(
                StorageErrorKind.PERMISSION_DENIED,
                "The phone would not open that file from Downloads.",
                error,
            )
        } ?: throw StorageException(
            StorageErrorKind.NOT_FOUND,
            "That file is no longer in Downloads.",
        )
    }

    override suspend fun openWrite(
        parentId: String,
        name: String,
        mimeType: String?,
    ): OutputStream = withContext(ioDispatcher) {
        if (!SftpPaths.isValidName(name)) {
            throw StorageException(
                StorageErrorKind.INVALID_NAME,
                "That name cannot be used in Downloads.",
            )
        }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mimeType ?: "application/octet-stream")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val target = try {
            resolver.insert(collection(), values)
        } catch (error: IllegalArgumentException) {
            throw StorageException(
                StorageErrorKind.INVALID_NAME,
                "Downloads would not accept that name.",
                error,
            )
        } catch (error: SecurityException) {
            throw StorageException(
                StorageErrorKind.PERMISSION_DENIED,
                "The phone would not let anything be written into Downloads.",
                error,
            )
        } ?: throw StorageException(
            StorageErrorKind.PERMISSION_DENIED,
            "The phone would not let anything be written into Downloads.",
        )
        val stream = try {
            resolver.openOutputStream(target)
        } catch (error: Exception) {
            // The pending entry must not be left behind reserving the name.
            runCatching { resolver.delete(target, null, null) }
            throw StorageException(
                StorageErrorKind.UNKNOWN,
                "The phone opened Downloads but would not take the file.",
                error,
            )
        } ?: run {
            runCatching { resolver.delete(target, null, null) }
            throw StorageException(
                StorageErrorKind.UNKNOWN,
                "The phone opened Downloads but would not take the file.",
            )
        }
        PendingDownloadStream(stream, target)
    }

    /**
     * A download being written. It becomes a real file only when it closes
     * cleanly; a failure anywhere along the way deletes the pending entry,
     * so a stopped copy never sits in Downloads looking finished.
     */
    private inner class PendingDownloadStream(
        delegate: OutputStream,
        private val target: Uri,
    ) : FilterOutputStream(delegate) {
        private val closed = AtomicBoolean(false)
        private var failed = false

        override fun write(byte: Int) = guarded { super.write(byte) }
        override fun write(bytes: ByteArray, offset: Int, length: Int) =
            guarded { super.write(bytes, offset, length) }
        override fun flush() = guarded { super.flush() }

        private fun guarded(block: () -> Unit) {
            try {
                block()
            } catch (error: IOException) {
                failed = true
                throw error
            }
        }

        override fun close() {
            if (!closed.compareAndSet(false, true)) return
            var writing: Throwable? = null
            try {
                super.close()
            } catch (error: Throwable) {
                writing = error
            }
            if (failed || writing != null) {
                runCatching { resolver.delete(target, null, null) }
                // A failure already reported by write/flush is the caller's to
                // see; only a failure of the close itself is raised here.
                if (!failed) writing?.let { throw it }
                return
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
            if (cleared == null || cleared < 1) {
                runCatching { resolver.delete(target, null, null) }
                throw IOException(
                    "The file was written but Downloads would not take it, so it " +
                        "was not kept.",
                )
            }
        }
    }

    /** Only an entry this provider issued may be read or deleted through it. */
    private fun downloadsUri(fileId: String): Uri {
        val uri = runCatching { Uri.parse(fileId) }.getOrNull()
        val collection = collection()
        if (uri == null || uri.authority != collection.authority ||
            !uri.path.orEmpty().startsWith(collection.path.orEmpty())
        ) {
            throw StorageException(
                StorageErrorKind.NOT_FOUND,
                "That file is no longer in Downloads.",
            )
        }
        return uri
    }

    private fun collection(): Uri =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            // The Downloads collection itself arrived in Android 10; before
            // that the same files live in the general external collection,
            // and asking for Downloads would crash the download outright.
            MediaStore.Files.getContentUri("external")
        }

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
