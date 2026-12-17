package com.engemaa.fileflow.app.automation

import android.content.Context
import com.engemaa.fileflow.core.model.Collection
import com.engemaa.fileflow.core.model.CollectionEntry
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import com.engemaa.fileflow.feature.browser.ports.Favourite
import com.engemaa.fileflow.app.data.CollectionStore
import com.engemaa.fileflow.app.data.FavouritesStore
import com.engemaa.fileflow.app.data.TagStore

/**
 * The app's own lists, as a rule can reach them.
 *
 * A rule walks real folders, so the entries it makes are the filesystem provider's
 * own: the same provider id and the same absolute path the browser uses, which is
 * what makes a tag a rule adds the same tag the file shows when it is opened.
 *
 * Nothing here removes anything. A rule can add a tag, a favourite or a collection
 * entry; taking one away is a person's decision made on the file itself, so a rule
 * can never quietly clear a list he built by hand.
 */
internal interface CatalogActions {

    /** False when the tag is not usable, so the run can refuse it and say why. */
    fun addTag(path: String, tag: String): Boolean

    fun addToFavourites(path: String): Boolean

    fun addToCollection(path: String, collection: String): Boolean
}

internal class AppCatalog(context: Context) : CatalogActions {

    private val tags = TagStore(context)
    private val favourites = FavouritesStore(context)
    private val collections = CollectionStore(context)

    override fun addTag(path: String, tag: String): Boolean {
        val clean = tag.trim()
        if (clean.isEmpty()) return false
        tags.setTag(FileSystemStorageProvider.PROVIDER_ID, path, clean, present = true)
        return true
    }

    override fun addToFavourites(path: String): Boolean {
        val name = path.substringAfterLast('/').ifBlank { path }
        favourites.add(
            Favourite(
                id = path,
                name = name,
                providerId = FileSystemStorageProvider.PROVIDER_ID,
            ),
        )
        return true
    }

    override fun addToCollection(path: String, collection: String): Boolean {
        val name = collection.trim()
        if (name.isEmpty()) return false
        val existing = collections.all().firstOrNull { it.name.equals(name, ignoreCase = true) }
        val target: Collection = existing ?: collections.create(name)
        collections.addEntry(
            target.id,
            CollectionEntry(
                providerId = FileSystemStorageProvider.PROVIDER_ID,
                fileId = path,
                name = path.substringAfterLast('/').ifBlank { path },
                isDirectory = false,
            ),
        )
        return true
    }
}
