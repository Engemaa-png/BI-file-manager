package com.engemaa.fileflow.core.storage.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.engemaa.fileflow.core.storage.StorageRoot

/**
 * Remembers the folders the user granted, so the app reopens where they were
 * without asking again.
 *
 * The grant itself lives in Android, not here: this only keeps the URIs and
 * re-takes the persisted permission so it survives a restart.
 */
class SafRootStore(context: Context) {

    private val appContext = context.applicationContext
    private val preferences =
        appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** Stores [uri] after the system picker returned it. */
    fun save(uri: Uri): StorageRoot {
        try {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (ignored: SecurityException) {
            // Some providers only hand out a read grant; reading still works.
        }
        val id = uri.toString()
        val stored = storedIds().toMutableSet()
        stored += id
        preferences.edit().putStringSet(KEY_ROOT_IDS, stored).apply()
        return StorageRoot(id = id, displayName = displayName(uri), providerId = SafStorageProvider.PROVIDER_ID)
    }

    fun roots(): List<StorageRoot> = storedIds().map { id ->
        StorageRoot(id = id, displayName = displayName(Uri.parse(id)), providerId = SafStorageProvider.PROVIDER_ID)
    }

    fun forget(root: StorageRoot) {
        val uri = Uri.parse(root.id)
        try {
            appContext.contentResolver.releasePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (ignored: SecurityException) {
            // Already released; the stored id still has to go.
        }
        val stored = storedIds().toMutableSet()
        stored -= root.id
        preferences.edit().putStringSet(KEY_ROOT_IDS, stored).apply()
        if (lastUsedRootId() == root.id) {
            preferences.edit().remove(KEY_LAST_USED).apply()
        }
    }

    /**
     * True while Android still holds the permission for [root].
     *
     * A grant can be taken away outside the app: the user can revoke it from the
     * system settings, and some devices drop grants after a restart. Asking this
     * is the difference between saying "this folder is out of reach" and showing
     * a permission error from deep inside a listing.
     */
    fun isGranted(root: StorageRoot): Boolean {
        val uri = Uri.parse(root.id)
        return try {
            appContext.contentResolver.persistedUriPermissions.any { permission ->
                permission.isReadPermission && permission.uri == uri
            }
        } catch (denied: SecurityException) {
            false
        }
    }

    /** The saved folders Android still lets the app read. */
    fun grantedRoots(): List<StorageRoot> = roots().filter { isGranted(it) }

    fun lastUsedRootId(): String? = preferences.getString(KEY_LAST_USED, null)

    fun setLastUsedRootId(rootId: String) {
        preferences.edit().putString(KEY_LAST_USED, rootId).apply()
    }

    private fun storedIds(): Set<String> =
        preferences.getStringSet(KEY_ROOT_IDS, emptySet())?.toSet() ?: emptySet()

    private fun displayName(uri: Uri): String {
        val treeDocumentId = try {
            DocumentsContract.getTreeDocumentId(uri)
        } catch (invalid: IllegalArgumentException) {
            return uri.lastPathSegment ?: "Selected folder"
        }
        val documentUri = DocumentsContract.buildDocumentUriUsingTree(uri, treeDocumentId)
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        return try {
            appContext.contentResolver.query(documentUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: "Selected folder"
        } catch (denied: SecurityException) {
            "Selected folder"
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "fileflow_roots"
        const val KEY_ROOT_IDS = "root_ids"
        const val KEY_LAST_USED = "last_used_root"
    }
}
