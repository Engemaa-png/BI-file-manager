package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.feature.browser.ports.CachedListing
import com.engemaa.fileflow.feature.browser.ports.ListingCache
import org.json.JSONObject

/**
 * Keeps the last reading of each folder on disk, so a folder that lives on a
 * server opens with what it held last time instead of an empty screen.
 *
 * It is a convenience, never the truth: the browser labels anything taken from
 * here with when it was read, and a fresh reading replaces it. The entries are
 * capped in number and in size, because this is a memory of what was seen, not a
 * copy of the folder.
 */
class PreferencesListingCache(context: Context) : ListingCache {

    private val preferences = context.applicationContext
        .getSharedPreferences("listing-cache", Context.MODE_PRIVATE)

    override fun read(providerId: String, folderId: String): CachedListing? {
        val stored = preferences.getString(keyFor(providerId, folderId), null) ?: return null
        val decoded = ListingSnapshot.decode(stored) ?: return null
        val (files, readAt) = decoded
        if (files.isEmpty()) return null
        return CachedListing(files = files, readAt = readAt)
    }

    override fun write(providerId: String, folderId: String, files: List<StorageFile>) {
        if (files.isEmpty() || files.size > MAX_ENTRIES) return
        val editor = preferences.edit()
        editor.putString(
            keyFor(providerId, folderId),
            ListingSnapshot.encode(files, System.currentTimeMillis()),
        )
        editor.apply()
        trimToLimit()
    }

    override fun forget(providerId: String, folderId: String) {
        preferences.edit().remove(keyFor(providerId, folderId)).apply()
    }

    /** Keeps the newest few folders, so the file cannot grow without end. */
    private fun trimToLimit() {
        val all = preferences.all
        if (all.size <= MAX_FOLDERS) return
        val oldestFirst = all.entries
            .mapNotNull { (key, value) ->
                val readAt = runCatching {
                    JSONObject(value as String).optLong("readAt", 0L)
                }.getOrDefault(0L)
                key to readAt
            }
            .sortedBy { it.second }
        val editor = preferences.edit()
        oldestFirst.take(all.size - MAX_FOLDERS).forEach { (key, _) -> editor.remove(key) }
        editor.apply()
    }

    private fun keyFor(providerId: String, folderId: String): String = providerId + "|" + folderId

    private companion object {
        const val MAX_FOLDERS = 30
        const val MAX_ENTRIES = 2000
    }
}
