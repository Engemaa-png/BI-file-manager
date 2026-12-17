package com.engemaa.fileflow.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Test
import com.engemaa.fileflow.feature.browser.ports.ListingAge

class ListingAgeTest {

    private val now = 1_800_000_000_000L

    @Test
    fun `seconds are a moment`() {
        assertEquals(ListingAge.Age(0L, ListingAge.Age.Unit.MOMENT), ListingAge.of(now - 20_000, now))
    }

    @Test
    fun `a minute is a minute`() {
        assertEquals(ListingAge.Age(1L, ListingAge.Age.Unit.ONE_MINUTE), ListingAge.of(now - 70_000, now))
    }

    @Test
    fun `minutes and hours and days each read as themselves`() {
        assertEquals(ListingAge.Age(12L, ListingAge.Age.Unit.MINUTES), ListingAge.of(now - 12 * 60_000L, now))
        assertEquals(ListingAge.Age(1L, ListingAge.Age.Unit.ONE_HOUR), ListingAge.of(now - 70 * 60_000L, now))
        assertEquals(ListingAge.Age(5L, ListingAge.Age.Unit.HOURS), ListingAge.of(now - 5 * 3_600_000L, now))
        assertEquals(ListingAge.Age(2L, ListingAge.Age.Unit.DAYS), ListingAge.of(now - 2 * 86_400_000L, now))
    }

    @Test
    fun `a clock that went backwards is not a negative age`() {
        assertEquals(ListingAge.Age(0L, ListingAge.Age.Unit.MOMENT), ListingAge.of(now + 60_000, now))
    }

    @Test
    fun `the notice keeps the same shape, and its words are made where it is shown`() {
        // The sentence is built from the resources now, in the language the app is speaking,
        // so this test holds the data the sentence is made from. The words themselves are
        // checked in the app, where the resources are.
        val readAt = now - 12 * 60_000L
        assertEquals(ListingAge.Age(12L, ListingAge.Age.Unit.MINUTES), ListingAge.of(readAt, now))
    }
}
