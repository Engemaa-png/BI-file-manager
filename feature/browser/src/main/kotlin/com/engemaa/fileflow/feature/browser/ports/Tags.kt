package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.model.TagAssignment

/**
 * Where tags live. The browser asks for the whole assignment and hands it to the
 * list, so the storage of tags stays the app's business.
 */
interface TagRepository {
    fun assignment(): TagAssignment

    /** Adds [tag] to one item, or takes it away again. */
    fun setTag(providerId: String, fileId: String, tag: String, present: Boolean)
}
