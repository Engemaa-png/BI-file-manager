package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TreemapTest {

    private val width = 300f
    private val height = 400f

    private fun sample() = listOf(
        "Videos" to 5_000L,
        "Photos" to 3_000L,
        "Music" to 1_500L,
        "Docs" to 400L,
        "Notes" to 100L,
    )

    @Test
    fun `the blocks fill the box without overlapping`() {
        val slices = Treemap.layout(sample(), width, height)
        assertEquals(5, slices.size)

        slices.forEach { slice ->
            assertTrue(slice.rect.left >= -0.01f)
            assertTrue(slice.rect.top >= -0.01f)
            assertTrue(slice.rect.right <= width + 0.5f)
            assertTrue(slice.rect.bottom <= height + 0.5f)
        }
        for (i in slices.indices) {
            for (j in i + 1 until slices.size) {
                assertFalse(
                    slices[i].label + " overlaps " + slices[j].label,
                    slices[i].rect.overlaps(slices[j].rect),
                )
            }
        }
        val covered = slices.sumOf { it.rect.area.toDouble() }
        assertTrue(
            "covered " + covered + " of " + (width * height),
            kotlin.math.abs(covered - width * height) < width * height * 0.02,
        )
    }

    @Test
    fun `each block is proportional to its weight`() {
        val slices = Treemap.layout(sample(), width, height)
        val total = sample().sumOf { it.second }.toDouble()
        val boxArea = width.toDouble() * height
        slices.forEach { slice ->
            val expected = boxArea * slice.weight / total
            val actual = slice.rect.area.toDouble()
            assertTrue(
                slice.label + " was " + actual + ", expected about " + expected,
                kotlin.math.abs(actual - expected) < boxArea * 0.02,
            )
        }
    }

    @Test
    fun `the biggest item is not a sliver`() {
        // A naive strip layout would make the largest block a thin band across
        // the whole box; squarified keeps it closer to square.
        val slices = Treemap.layout(sample(), width, height)
        val biggest = slices.maxByOrNull { it.rect.area }!!
        val ratio = biggest.rect.width / biggest.rect.height
        assertTrue("aspect ratio was " + ratio, ratio > 0.25f && ratio < 4f)
    }

    @Test
    fun `everything past the limit is gathered into one block`() {
        val many = (1..40).map { "Folder " + it to (100L - it) }
        val slices = Treemap.layout(many, width, height, maxSlices = 10)
        assertEquals(11, slices.size)
        assertTrue(slices.any { it.label == Treemap.EVERYTHING_ELSE })
        val total = many.sumOf { it.second }
        assertEquals(total, slices.sumOf { it.weight })
    }

    @Test
    fun `nothing to draw is not a crash`() {
        assertTrue(Treemap.layout(emptyList(), width, height).isEmpty())
        assertTrue(Treemap.layout(sample(), 0f, height).isEmpty())
        assertTrue(Treemap.layout(sample(), width, 0f).isEmpty())
        assertTrue(Treemap.layout(listOf("Empty" to 0L), width, height).isEmpty())
        assertTrue(Treemap.layout(sample(), width, height, maxSlices = 0).isEmpty())
    }

    @Test
    fun `one item fills the whole box`() {
        val slices = Treemap.layout(listOf("Only" to 42L), width, height)
        assertEquals(1, slices.size)
        val rect = slices.first().rect
        assertEquals(width.toDouble(), rect.width.toDouble(), 0.5)
        assertEquals(height.toDouble(), rect.height.toDouble(), 0.5)
    }

    @Test
    fun `a tiny item next to a huge one is still placed`() {
        val slices = Treemap.layout(listOf("Huge" to 1_000_000L, "Tiny" to 1L), width, height)
        assertEquals(2, slices.size)
        val tiny = slices.first { it.label == "Tiny" }.rect
        assertTrue(tiny.width >= 0f && tiny.height >= 0f)
        assertFalse(slices[0].rect.overlaps(slices[1].rect))
    }
}
