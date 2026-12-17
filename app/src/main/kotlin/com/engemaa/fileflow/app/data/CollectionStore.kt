package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.model.Collection
import com.engemaa.fileflow.core.model.CollectionEntry
import com.engemaa.fileflow.core.model.CollectionRules
import com.engemaa.fileflow.feature.browser.ports.CollectionRepository
import org.json.JSONArray
import org.json.JSONObject

/**
 * Collections kept in the app's own preferences as one JSON array.
 *
 * A collection holds references only: the provider id and the item id of every
 * entry. Nothing is copied, moved, or written into the files, which is what lets
 * one file sit in several collections at once.
 */
class CollectionStore(context: Context) : CollectionRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun all(): List<Collection> = read().sortedBy { it.name.lowercase() }

    override fun create(name: String): Collection {
        val clean = CollectionRules.normalize(name)
        val collections = read().toMutableList()
        val created = Collection(id = "collection-" + System.currentTimeMillis(), name = clean)
        collections += created
        write(collections)
        return created
    }

    override fun setDestination(collectionId: String, folderId: String?, folderName: String?) {
        write(
            read().map { collection ->
                if (collection.id == collectionId) {
                    collection.copy(
                        destinationFolderId = folderId,
                        destinationFolderName = folderName,
                    )
                } else {
                    collection
                }
            },
        )
    }

    override fun delete(id: String) {
        write(read().filterNot { it.id == id })
    }

    override fun addEntry(collectionId: String, entry: CollectionEntry) {
        write(
            read().map { collection ->
                if (collection.id == collectionId) {
                    CollectionRules.withEntry(collection, entry)
                } else {
                    collection
                }
            },
        )
    }

    override fun followFile(
        providerId: String,
        fileId: String,
        newFileId: String,
        newName: String,
    ) {
        write(
            read().map { collection ->
                CollectionRules.withFollowedEntry(
                    collection = collection,
                    providerId = providerId,
                    fileId = fileId,
                    newFileId = newFileId,
                    newName = newName,
                )
            },
        )
    }

    override fun removeEntry(collectionId: String, providerId: String, fileId: String) {
        write(
            read().map { collection ->
                if (collection.id == collectionId) {
                    CollectionRules.withoutEntry(collection, providerId, fileId)
                } else {
                    collection
                }
            },
        )
    }

    private fun read(): List<Collection> {
        val raw = preferences.getString(KEY_COLLECTIONS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val json = array.optJSONObject(index) ?: return@mapNotNull null
                val id = json.optString("id").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val name = json.optString("name")
                val entries = json.optJSONArray("entries") ?: JSONArray()
                Collection(
                    id = id,
                    name = name,
                    destinationFolderId = json.optString("destinationFolderId")
                        .takeIf { it.isNotEmpty() },
                    destinationFolderName = json.optString("destinationFolderName")
                        .takeIf { it.isNotEmpty() },
                    entries = (0 until entries.length()).mapNotNull { entryIndex ->
                        val entry = entries.optJSONObject(entryIndex) ?: return@mapNotNull null
                        CollectionEntry(
                            providerId = entry.optString("providerId"),
                            fileId = entry.optString("fileId"),
                            name = entry.optString("name"),
                            isDirectory = entry.optBoolean("isDirectory"),
                        )
                    },
                )
            }
        } catch (broken: Exception) {
            emptyList()
        }
    }

    private fun write(collections: List<Collection>) {
        val array = JSONArray()
        collections.forEach { collection ->
            val entries = JSONArray()
            collection.entries.forEach { entry ->
                entries.put(
                    JSONObject()
                        .put("providerId", entry.providerId)
                        .put("fileId", entry.fileId)
                        .put("name", entry.name)
                        .put("isDirectory", entry.isDirectory),
                )
            }
            array.put(
                JSONObject()
                    .put("id", collection.id)
                    .put("name", collection.name)
                    .put("destinationFolderId", collection.destinationFolderId.orEmpty())
                    .put("destinationFolderName", collection.destinationFolderName.orEmpty())
                    .put("entries", entries),
            )
        }
        preferences.edit().putString(KEY_COLLECTIONS, array.toString()).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "catfe_collections"
        const val KEY_COLLECTIONS = "collections"
    }
}
