package com.engemaa.fileflow.core.model

/**
 * What a search found, as data.
 *
 * The search screen says this in the phone's language, so the engine and the index say what
 * happened and the screen says how to read it. The counts are here rather than as sentences
 * because Arabic has a shape for one, for two and for a handful that English and German do
 * not, and because a sentence built in a module with no resources could only ever be English.
 */
sealed interface SearchSummary {

    /** A live scan of the folders: [hits] found while walking [scanned] items. */
    data class LiveScan(
        val hits: Int,
        val scanned: Int,
        /** True when the walk stopped at its own limit rather than at the end. */
        val stoppedEarly: Boolean = false,
    ) : SearchSummary

    /** The index was asked: [hits] matches across [asked] groups. */
    data class FromIndexes(val hits: Int, val asked: Int) : SearchSummary

    /** One named group was asked. */
    data class FromGroup(val hits: Int, val groupName: String) : SearchSummary
}

/** How old an index group's build is, for the line that says where the results came from. */
data class IndexAge(
    val exists: Boolean,
    val entries: Int,
    val builtAt: Long,
)

/** Where a search's results came from, as data. */
sealed interface SearchNote {

    /** A live scan of the folders, either asked for or fallen back to. */
    data class LiveScan(val fellBack: Boolean) : SearchNote

    /** One named group answered, and this is how old its build is. */
    data class FromOneGroup(val groupName: String, val age: IndexAge) : SearchNote

    /** Several groups were asked; this is how old the newest build among them is. */
    data class FromNewest(val groups: Int, val age: IndexAge) : SearchNote

    /**
     * The indexes answered first and the folders were walked for the rest.
     *
     * A smart search asks the indexes, then looks in the folders for what they do
     * not have: an index only knows the files that were there when it was built, so
     * a search that stopped at it left out everything made since.
     */
    data class IndexThenFolders(val fromIndex: Int) : SearchNote
}
