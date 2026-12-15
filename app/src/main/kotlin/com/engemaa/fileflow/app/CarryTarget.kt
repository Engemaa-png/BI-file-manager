package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.storage.StorageProvider

/**
 * The other side of a screen that holds two folders.
 *
 * It is a provider and a folder rather than a screen, so the copy goes through the same
 * carry as every other one: same progress, same history entry, same rules about a name that
 * is already taken.
 */
internal data class CarryTarget(
    val provider: StorageProvider,
    val folderId: String,
    /** What the other side is showing, for the sheet line and the message afterwards. */
    val name: String,
)
