package com.engemaa.fileflow.feature.browser.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/**
 * One drag in a manual arrangement.
 *
 * It follows the row he grabbed, not the position that row was in: a list can be rebuilt
 * while a finger is down - a folder's counts arrive, a tag filter changes, a refresh lands -
 * and a drag that remembered a position would then be moving a different row, which is what
 * made the list jump to another order and back under the finger. Everything here is by id.
 */
class ManualDrag {

    /**
     * The row he is holding, or null when nothing is being dragged.
     *
     * Held as state, so the rows redraw as the drag moves without the screen keeping a
     * second copy of where it is.
     */
    var id: String? by mutableStateOf(null)
        private set

    /** How far it has been dragged from where it started, downwards being positive. */
    var offset: Float by mutableFloatStateOf(0f)
        private set

    fun start(id: String) {
        this.id = id
        offset = 0f
    }

    fun drag(by: Float) {
        if (id != null) offset += by
    }

    fun stop() {
        id = null
        offset = 0f
    }

    /** Where the row he grabbed sits now, or null if it has left the list meanwhile. */
    fun from(ids: List<String>): Int? {
        val wanted = id ?: return null
        val index = ids.indexOf(wanted)
        return if (index < 0) null else index
    }

    /** The place it lands in, from how far it was dragged and how tall a row is. */
    fun target(from: Int, rowHeight: Float, count: Int): Int? {
        if (id == null || rowHeight <= 0f || count <= 0) return null
        return (from + (offset / rowHeight).roundToInt()).coerceIn(0, count - 1)
    }
}
