package com.engemaa.fileflow.core.storage.android

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.ShareUriSource
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads and writes a folder the user picked with the system folder picker,
 * through the Storage Access Framework.
 *
 * This is the only way the app touches storage. There is no broad storage
 * permission and no attempt to read folders the user did not grant, which is
 * why the app cannot promise access to everything on the device.
 */
class SafStorageProvider(
    private val context: Context,
    private val treeUri: Uri,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : StorageProvider, ShareUriSource {

    private val resolver = context.contentResolver

    /** Document id of the folder the user granted. */
    val rootDocumentId: String = DocumentsContract.getTreeDocumentId(treeUri)

    private val rootDocumentUri: Uri =
        DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocumentId)

    override val providerId: String = PROVIDER_ID

    override fun shareUriFor(fileId: String): String? = documentUriFor(fileId).toString()

    override suspend fun capabilities(fileId: String?): ProviderCapabilities =
        ProviderCapabilities(
            canRead = true,
            canWrite = true,
            canCreateDirectory = true,
            canRename = true,
            canDelete = true,
            canSearch = false,
            supportsStreaming = true,
        )

    override suspend fun list(parentId: String): List<StorageFile> = withContext(ioDispatcher) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val result = mutableListOf<StorageFile>()
        try {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val mimeType = cursor.getString(2)
                    val size = if (cursor.isNull(3)) null else cursor.getLong(3)
                    val modified = if (cursor.isNull(4)) null else cursor.getLong(4)
                    val isDirectory = mimeType == DocumentsContract.Document.MIME_TYPE_DIR
                    result += StorageFile(
                        id = id,
                        name = name,
                        parentId = parentId,
                        isDirectory = isDirectory,
                        size = if (isDirectory) null else size,
                        modifiedAt = modified,
                        mimeType = mimeType,
                        providerId = providerId,
                    )
                }
            }
        } catch (denied: SecurityException) {
            throw permissionDenied(denied)
        }
        result
    }

    override suspend fun get(fileId: String): StorageFile? = withContext(ioDispatcher) {
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        try {
            resolver.query(documentUriFor(fileId), projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val mimeType = cursor.getString(2)
                val isDirectory = mimeType == DocumentsContract.Document.MIME_TYPE_DIR
                StorageFile(
                    id = cursor.getString(0),
                    name = cursor.getString(1),
                    parentId = null,
                    isDirectory = isDirectory,
                    size = if (cursor.isNull(3) || isDirectory) null else cursor.getLong(3),
                    modifiedAt = if (cursor.isNull(4)) null else cursor.getLong(4),
                    mimeType = mimeType,
                    providerId = providerId,
                )
            }
        } catch (missing: FileNotFoundException) {
            null
        } catch (denied: SecurityException) {
            throw permissionDenied(denied)
        }
    }

    override suspend fun createDirectory(parentId: String, name: String): StorageFile =
        withContext(ioDispatcher) {
            val created = try {
                DocumentsContract.createDocument(
                    resolver,
                    documentUriFor(parentId),
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    name,
                )
            } catch (denied: SecurityException) {
                throw permissionDenied(denied)
            } ?: throw StorageException(StorageErrorKind.UNKNOWN, "The folder could not be created.")

            StorageFile(
                id = DocumentsContract.getDocumentId(created),
                name = name,
                parentId = parentId,
                isDirectory = true,
                size = null,
                modifiedAt = System.currentTimeMillis(),
                mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                providerId = providerId,
            )
        }

    override suspend fun rename(fileId: String, newName: String): StorageFile =
        withContext(ioDispatcher) {
            try {
                DocumentsContract.renameDocument(resolver, documentUriFor(fileId), newName)
                    ?: throw StorageException(
                        StorageErrorKind.NOT_SUPPORTED,
                        "This location does not allow renaming.",
                    )
            } catch (denied: SecurityException) {
                throw permissionDenied(denied)
            }
            get(fileId)?.copy(name = newName)
                ?: throw StorageException(StorageErrorKind.NOT_FOUND, "That item no longer exists.")
        }

    override suspend fun delete(fileId: String) = withContext(ioDispatcher) {
        try {
            val deleted = DocumentsContract.deleteDocument(resolver, documentUriFor(fileId))
            if (!deleted) {
                throw StorageException(StorageErrorKind.UNKNOWN, "That item could not be deleted.")
            }
        } catch (missing: FileNotFoundException) {
            throw StorageException(StorageErrorKind.NOT_FOUND, "That item no longer exists.", missing)
        } catch (denied: SecurityException) {
            throw permissionDenied(denied)
        }
    }

    override suspend fun openRead(fileId: String): InputStream = withContext(ioDispatcher) {
        try {
            resolver.openInputStream(documentUriFor(fileId))
                ?: throw StorageException(StorageErrorKind.NOT_FOUND, "That file could not be opened.")
        } catch (missing: FileNotFoundException) {
            throw StorageException(StorageErrorKind.NOT_FOUND, "That file no longer exists.", missing)
        } catch (denied: SecurityException) {
            throw permissionDenied(denied)
        }
    }

    override suspend fun openWrite(
        parentId: String,
        name: String,
        mimeType: String?,
    ): OutputStream = withContext(ioDispatcher) {
        val created = try {
            DocumentsContract.createDocument(
                resolver,
                documentUriFor(parentId),
                mimeType ?: DEFAULT_MIME_TYPE,
                name,
            )
        } catch (denied: SecurityException) {
            throw permissionDenied(denied)
        } ?: throw StorageException(StorageErrorKind.UNKNOWN, "The file could not be created.")

        try {
            resolver.openOutputStream(created, WRITE_MODE)?.let { return@withContext it }
                ?: throw StorageException(StorageErrorKind.UNKNOWN, "The file could not be written.")
        } catch (denied: SecurityException) {
            throw permissionDenied(denied)
        }
    }

    private fun documentUriFor(documentId: String): Uri =
        if (documentId == rootDocumentId) {
            rootDocumentUri
        } else {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
        }

    private fun permissionDenied(cause: Throwable) = StorageException(
        StorageErrorKind.PERMISSION_DENIED,
        "Access to that folder was not granted.",
        cause,
    )

    companion object {
        const val PROVIDER_ID = "saf"

        /** "wt" truncates an existing document instead of appending to it. */
        private const val WRITE_MODE = "wt"

        private const val DEFAULT_MIME_TYPE = "application/octet-stream"
    }
}
