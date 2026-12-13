package com.engemaa.fileflow.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListingAgeTest {

    private val now = 1_800_000_000_000L

    @Test
    fun `seconds are a moment`() {
        assertEquals("a moment ago", ListingAge.of(now - 20_000, now))
    }

    @Test
    fun `a minute is a minute`() {
        assertEquals("a minute ago", ListingAge.of(now - 70_000, now))
    }

    @Test
    fun `minutes and hours and days each read as themselves`() {
        assertEquals("12 minutes ago", ListingAge.of(now - 12 * 60_000L, now))
        assertEquals("an hour ago", ListingAge.of(now - 70 * 60_000L, now))
        assertEquals("5 hours ago", ListingAge.of(now - 5 * 3_600_000L, now))
        assertEquals("2 days ago", ListingAge.of(now - 2 * 86_400_000L, now))
    }

    @Test
    fun `a clock that went backwards is not a negative age`() {
        assertEquals("a moment ago", ListingAge.of(now + 60_000, now))
    }

    @Test
    fun `the notice says what is on screen and what is happening`() {
        val readAt = now - 12 * 60_000L
        assertTrue(
            ListingAge.notice(readAt, now, reading = true, failed = false)
                .startsWith("Showing what was read 12 minutes ago. Reading"),
        )
        assertTrue(
            ListingAge.notice(readAt, now, reading = false, failed = true)
                .contains("could not be read again"),
        )
    }
}
