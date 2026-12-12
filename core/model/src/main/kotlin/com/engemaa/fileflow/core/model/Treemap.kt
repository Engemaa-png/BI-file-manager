package com.engemaa.fileflow.core.model

/**
 * A rectangle in a treemap, in the same units as the box it was laid out in.
 */
data class TreemapRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val area: Float get() = width * height

    fun contains(x: Float, y: Float): Boolean =
        x >= left && x <= right && y >= top && y <= bottom

    /** True when two rectangles share any surface at all. */
    fun overlaps(other: TreemapRect): Boolean =
        left < other.right - EPSILON &&
            other.left < right - EPSILON &&
            top < other.bottom - EPSILON &&
            other.top < bottom - EPSILON

    private companion object {
        const val EPSILON = 0.01f
    }
}

/** One block of the treemap: what it stands for, how much it weighs, where it goes. */
data class TreemapSlice(
    val label: String,
    val weight: Long,
    val rect: TreemapRect,
)

/**
 * Lays out a treemap: every item gets a rectangle whose area is proportional to
 * its weight, and the rectangles together fill the box without overlapping.
 *
 * This is the squarified variant, which keeps blocks close to square instead of
 * producing the long slivers a naive strip layout gives when one item is far
 * bigger than the rest. It is plain arithmetic on purpose: the drawing is a
 * canvas, but the question of what goes where can be tested without one.
 *
 * Items are taken largest first up to [maxSlices]; everything left over is
 * gathered into one block so the areas still add up to the whole box. A weight
 * of zero or less is dropped, because a block with no area cannot be seen and
 * would only crowd out one that can.
 */
object Treemap {

    const val EVERYTHING_ELSE = "Everything else"

    fun layout(
        items: List<Pair<String, Long>>,
        width: Float,
        height: Float,
        maxSlices: Int = 20,
    ): List<TreemapSlice> {
        if (width <= 0f || height <= 0f || maxSlices <= 0) return emptyList()
        val sorted = items.filter { it.second > 0L }.sortedByDescending { it.second }
        if (sorted.isEmpty()) return emptyList()

        val kept = sorted.take(maxSlices)
        val rest = sorted.drop(maxSlices).sumOf { it.second }
        val blocks = if (rest > 0L) kept + (EVERYTHING_ELSE to rest) else kept
        val total = blocks.sumOf { it.second }.toDouble()
        if (total <= 0.0) return emptyList()

        val scale = (width * height) / total
        val areas = blocks.map { it.first to it.second * scale }

        val slices = mutableListOf<TreemapSlice>()
        var free = TreemapRect(0f, 0f, width, height)
        var index = 0
        val weights = blocks.map { it.second }
        while (index < areas.size) {
            val side = minOf(free.width, free.height).toDouble()
            if (side <= 0f) break
            // Grow the row while the worst aspect ratio keeps improving.
            var end = index + 1
            var currentWorst = worst(areas.subList(index, end).map { it.second }, side)
            while (end < areas.size) {
                val candidate = worst(areas.subList(index, end + 1).map { it.second }, side)
                if (candidate > currentWorst) break
                currentWorst = candidate
                end++
            }
            val row = areas.subList(index, end)
            val rowArea = row.sumOf { it.second }.toFloat()
            val placed = placeRow(row.map { it.first }, row.map { it.second.toFloat() }, rowArea, free)
            placed.first.forEachIndexed { offset, rect ->
                slices += TreemapSlice(
                    label = row[offset].first,
                    weight = weights[index + offset],
                    rect = rect,
                )
            }
            free = placed.second
            index = end
        }
        return slices
    }

    /** The worst width-to-height ratio in a row of areas laid along [side]. */
    private fun worst(areas: List<Double>, side: Double): Double {
        if (areas.isEmpty() || side <= 0.0) return Double.MAX_VALUE
        val sum = areas.sum()
        if (sum <= 0.0) return Double.MAX_VALUE
        val biggest = areas.max()
        val smallest = areas.min()
        val sideSquared = side * side
        val sumSquared = sum * sum
        return maxOf(sideSquared * biggest / sumSquared, sumSquared / (sideSquared * smallest))
    }

    /**
     * Lays one row along the shorter side of [free] and returns the rectangles
     * plus the box that is left.
     */
    private fun placeRow(
        labels: List<String>,
        areas: List<Float>,
        rowArea: Float,
        free: TreemapRect,
    ): Pair<List<TreemapRect>, TreemapRect> {
        if (rowArea <= 0f) return emptyList<TreemapRect>() to free
        val alongWidth = free.width <= free.height
        val thickness = rowArea / (if (alongWidth) free.width else free.height)
        val rects = mutableListOf<TreemapRect>()
        var offset = 0f
        areas.forEach { area ->
            val length = if (thickness <= 0f) 0f else area / thickness
            rects += if (alongWidth) {
                TreemapRect(
                    left = free.left + offset,
                    top = free.top,
                    right = free.left + offset + length,
                    bottom = free.top + thickness,
                )
            } else {
                TreemapRect(
                    left = free.left,
                    top = free.top + offset,
                    right = free.left + thickness,
                    bottom = free.top + offset + length,
                )
            }
            offset += length
        }
        val remaining = if (alongWidth) {
            TreemapRect(free.left, free.top + thickness, free.right, free.bottom)
        } else {
            TreemapRect(free.left + thickness, free.top, free.right, free.bottom)
        }
        return rects to remaining
    }
}
