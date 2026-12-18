package com.engemaa.fileflow.app.services

import android.content.Context
import com.engemaa.fileflow.app.data.RecentDeleteStore
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageProvider
import com.engemaa.fileflow.feature.browser.ports.HeldDelete
import com.engemaa.fileflow.feature.browser.ports.RecentDeleteBridge

/** The five-minute holding area, over the app's own storage. */
class ProviderRecentDeletes(
    context: Context,
    private val provider: StorageProvider,
) : RecentDeleteBridge {

    private val store = RecentDeleteStore(context.applicationContext)

    override suspend fun hold(file: StorageFile, parentId: String, parentName: String): String? =
        store.hold(provider = provider, file = file, parentId = parentId, parentName = parentName)

    override fun held(holdId: String): HeldDelete? =
        store.meta(holdId)?.let { meta ->
            HeldDelete(parentName = meta.parentName, name = meta.name, expiresAt = meta.expiresAt)
        }

    override suspend fun restore(holdId: String): Boolean = store.restore(provider, holdId)

    override fun drop(holdId: String) = store.drop(holdId)

    override fun purge() = store.purge()
}
