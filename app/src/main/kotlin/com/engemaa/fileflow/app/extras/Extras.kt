package com.engemaa.fileflow.app.extras

/**
 * One extra, as this build has it.
 *
 * The app cannot refer to the extras module directly, because the simple edition is this
 * repository with `extras/` deleted and a direct reference would stop that build. So the list
 * arrives through one call by name, and its absence is not an error: it is the simple edition,
 * which has no extras and says so.
 */
data class Extra(
    val id: String,
    val title: String,
    val summary: String,
    val available: Boolean,
)

object Extras {

    /**
     * What this build offers, or nothing when the folder is not here.
     *
     * The class name is the only string that ties the app to the extras folder, and it is looked
     * up rather than imported: that is what makes deleting the folder a complete way to build
     * the simple edition. A failure here is quiet on purpose - an extra that cannot be read is
     * an extra that is not in this build, not a reason for the app not to open.
     */
    fun all(): List<Extra> = runCatching {
        val type = Class.forName("com.engemaa.fileflow.extras.PluginList")
        val entries = type.getMethod("all").invoke(null) as? List<*> ?: return emptyList()
        entries.mapNotNull { entry ->
            val item = entry as? Any ?: return@mapNotNull null
            val fields = item.javaClass
            Extra(
                id = fields.getMethod("getId").invoke(item) as? String ?: return@mapNotNull null,
                title = fields.getMethod("getTitle").invoke(item) as? String ?: "",
                summary = fields.getMethod("getSummary").invoke(item) as? String ?: "",
                available = fields.getMethod("getAvailable").invoke(item) as? Boolean ?: false,
            )
        }
    }.getOrDefault(emptyList())
}
