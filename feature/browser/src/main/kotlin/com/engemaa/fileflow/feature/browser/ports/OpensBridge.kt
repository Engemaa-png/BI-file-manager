package com.engemaa.fileflow.feature.browser.ports

/**
 * How often he has opened something.
 *
 * The search ranks by what he actually uses, and "what he uses" is not a guess about what is
 * important: it is the count of times he opened it. Kept by the app, which owns the storage.
 */
interface OpensBridge {

    fun count(providerId: String, fileId: String): Int

    /** One more open, which is what moves a file up the next time he searches. */
    fun record(providerId: String, fileId: String)
}
