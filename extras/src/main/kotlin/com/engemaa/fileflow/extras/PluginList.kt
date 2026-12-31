package com.engemaa.fileflow.extras

/**
 * One extra, as the app shows it.
 *
 * It is data rather than a screen: the app lists what is here, and an extra that is not built
 * yet says so. [available] is what makes the difference between "Coming soon" and a thing he can
 * open, so it is set by hand per extra and never guessed from whether code exists.
 */
data class PluginEntry(
    val id: String,
    val title: String,
    val summary: String,
    val available: Boolean,
)

/**
 * Everything this folder offers.
 *
 * The app reaches this through one reflective call, because it has to build when this folder is
 * gone: the simple edition is this repository with `extras/` deleted, and a direct reference
 * would stop that build dead. So the list is plain data with no Android in it.
 */
object PluginList {

    @JvmStatic
    fun all(): List<PluginEntry> = listOf(
        PluginEntry(
            id = "rar",
            title = "RAR",
            summary = "Opening RAR archives, and nothing else: this build reads them and never writes one. It is an extra because the library that reads RAR is under the UnRAR licence, which the simple edition does not carry.",
            available = true,
        ),
        PluginEntry(
            id = "coming-soon",
            title = "Coming soon",
            summary = "The first placeholder extra. It is here so the arrangement is visible: a folder of its own, listed in the app, and built into the full edition only.",
            available = false,
        ),
    )
}
