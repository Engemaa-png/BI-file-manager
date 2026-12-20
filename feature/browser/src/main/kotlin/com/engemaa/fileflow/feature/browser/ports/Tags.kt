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

    /**
     * Remembers what an item is called and where it was when it was tagged.
     *
     * A tag is stored against an id, and an id cannot say where the thing lives. He asked
     * for a screen holding every tag with where it is, so the name and the place are
     * written down at the moment he tags something, when both are in hand. A default that
     * does nothing keeps a repository that does not store them working.
     */
    fun note(providerId: String, fileId: String, name: String, place: String?) {}
}
