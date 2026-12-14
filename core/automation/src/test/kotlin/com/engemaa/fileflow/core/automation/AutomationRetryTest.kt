package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationRetryTest {

    @Test
    fun `work that works first time is tried once`() {
        var tries = 0
        val attempt = RetryPolicy.DEFAULT.attempt(
            block = { tries++; true },
            succeeded = { it },
        )
        assertEquals(1, attempt.attempts)
        assertEquals(1, tries)
        assertTrue(attempt.result)
    }

    @Test
    fun `work that fails once and then works is tried twice`() {
        var tries = 0
        val attempt = RetryPolicy(attempts = 2, pauseMillis = 0).attempt(
            block = { tries++; tries == 2 },
            succeeded = { it },
        )
        assertEquals(2, attempt.attempts)
        assertTrue(attempt.result)
    }

    @Test
    fun `work that keeps failing stops at the limit instead of looping`() {
        var tries = 0
        val attempt = RetryPolicy(attempts = 3, pauseMillis = 0).attempt(
            block = { tries++; false },
            succeeded = { it },
        )
        assertEquals(3, attempt.attempts)
        assertEquals(3, tries)
        assertFalse(attempt.result)
    }

    @Test
    fun `a half-made thing is cleaned up before the second attempt`() {
        var cleaned = 0
        RetryPolicy(attempts = 2, pauseMillis = 0).attempt(
            block = { false },
            succeeded = { it },
            beforeRetry = { cleaned++ },
        )
        assertEquals(1, cleaned)
    }

    @Test
    fun `a policy of one attempt never retries`() {
        var tries = 0
        val attempt = RetryPolicy.ONCE.attempt(
            block = { tries++; false },
            succeeded = { it },
        )
        assertEquals(1, attempt.attempts)
        assertEquals(1, tries)
    }
}
