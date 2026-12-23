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

    /**
     * The order after one more movement, with the lifted row's offset shortened by a row for
     * every place it gained.
     *
     * This is the rule the list follows: past the middle of a neighbour, the two trade
     * places right there, while the finger is still down. It is pure so the rule can be
     * tested without a finger, and so the render can show the frames of a drag.
     */
    fun settle(
        order: List<String>,
        rowHeight: Float,
        /** Whether the list keeps folders above files, which the drop also holds it to. */
        foldersApart: Boolean = false,
        /** Which kind each id is, so a grouped list can refuse a trade across the two. */
        kinds: Map<String, Boolean> = emptyMap(),
    ): List<String> {
        val held = id ?: return order
        if (rowHeight <= 0f) return order
        if (order.indexOf(held) < 0) return order
        // Every place it has earned is taken now rather than one per frame: a fast finger
        // crosses two rows between two movements, and taking them one at a time made the
        // list arrive after the finger had stopped, which is the second half of the jumping
        // he described. The loop always ends, because each step costs a whole row of offset
        // and the row runs out of places to go.
        var current = order
        var steps = 0
        while (steps <= order.size) {
            steps++
            val at = current.indexOf(held)
            if (at < 0) return current
            val below = current.getOrNull(at + 1)
            val above = current.getOrNull(at - 1)
            val belowIsOther = foldersApart && below != null && kinds[below] != kinds[held]
            val aboveIsOther = foldersApart && above != null && kinds[above] != kinds[held]
            if (offset > rowHeight / 2f && at < current.lastIndex && !belowIsOther) {
                offset -= rowHeight
                current = current.toMutableList().apply { add(at + 1, removeAt(at)) }
                continue
            }
            if (offset < -rowHeight / 2f && at > 0 && !aboveIsOther) {
                offset += rowHeight
                current = current.toMutableList().apply { add(at - 1, removeAt(at)) }
                continue
            }
            return current
        }
        return current
    }

    /** The place it lands in, from how far it was dragged and how tall a row is. */
    fun target(from: Int, rowHeight: Float, count: Int): Int? {
        if (id == null || rowHeight <= 0f || count <= 0) return null
        return (from + (offset / rowHeight).roundToInt()).coerceIn(0, count - 1)
    }
}
