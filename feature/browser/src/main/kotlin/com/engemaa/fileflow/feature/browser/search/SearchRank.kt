package com.engemaa.fileflow.feature.browser.search

import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.SearchHit

/**
 * Which result comes first.
 *
 * The index answers "does it match"; this answers "which of these did he mean". Three things
 * decide it, in the order a person would: how well the name matches what he typed, how
 * recently the file changed, and how often he has opened it before - the last of those being
 * the one that makes the search feel like it knows him rather than the folder.
 */
object SearchRank {

    /** How well the words match, before anything else is counted. */
    private const val NAME_START = 100
    private const val NAME_WORD_START = 80
    private const val NAME_INSIDE = 60
    private const val PATH = 25

    /** Recency, as steps rather than a curve: a week old is not a fraction of a day old. */
    private const val TODAY = 20
    private const val THIS_WEEK = 12
    private const val THIS_MONTH = 6

    /** Every open counts a little, up to a point where it stops telling us anything new. */
    private const val PER_OPEN = 3
    private const val OPENS_COUNTED = 10

    fun score(
        file: StorageFile,
        folderPath: String,
        text: String,
        opens: Int = 0,
        now: Long = System.currentTimeMillis(),
    ): Int {
        val words = text.trim().split(WHITESPACE).filter { it.isNotEmpty() }.map { it.lowercase() }
        val name = file.name.lowercase()
        var score = 0
        if (words.isNotEmpty()) {
            score += when {
                words.all { name.startsWith(it) } -> NAME_START
                words.all { word -> name.split(WHITESPACE).any { it.startsWith(word) } } ->
                    NAME_WORD_START
                words.all { name.contains(it) } -> NAME_INSIDE
                words.all { folderPath.lowercase().contains(it) } -> PATH
                else -> 0
            }
        }
        val modified = file.modifiedAt
        if (modified != null) {
            val age = now - modified
            score += when {
                age <= DAY -> TODAY
                age <= WEEK -> THIS_WEEK
                age <= MONTH -> THIS_MONTH
                else -> 0
            }
        }
        score += minOf(opens, OPENS_COUNTED) * PER_OPEN
        return score
    }

    /**
     * The hits, best first.
     *
     * Folders stay above files of the same score, because a folder is a place he can go and a
     * file is a thing he opens: when both answer the same, the place is the better guess.
     */
    fun order(
        hits: List<SearchHit>,
        text: String,
        opens: (StorageFile) -> Int = { 0 },
        now: Long = System.currentTimeMillis(),
    ): List<SearchHit> = hits
        .map { hit -> hit to score(hit.file, hit.folderPath, text, opens(hit.file), now) }
        .sortedWith(
            compareByDescending<Pair<SearchHit, Int>> { it.second }
                .thenByDescending { it.first.file.isDirectory }
                .thenBy { it.first.file.name.lowercase() },
        )
        .map { it.first }

    private const val DAY = 24L * 60 * 60 * 1000
    private const val WEEK = 7 * DAY
    private const val MONTH = 30 * DAY
    private val WHITESPACE = Regex("\\s+")
}
