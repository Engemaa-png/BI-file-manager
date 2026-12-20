package com.engemaa.fileflow.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.services.LongOperationPolicy

/**
 * When a long operation earns a notification, and what it says.
 *
 * A notification for every small copy would teach him to ignore the ones that matter, so the
 * wait is part of the behaviour rather than a detail: an operation still running after it is
 * one he can no longer watch on the screen.
 */
class LongOperationPolicyTest {

    @Test
    fun `a short operation never shows anything`() {
        assertFalse(LongOperationPolicy.worthNotifying(0))
        assertFalse(LongOperationPolicy.worthNotifying(1_500))
        assertFalse(LongOperationPolicy.worthNotifying(LongOperationPolicy.PROMOTE_AFTER_MILLIS - 1))
    }

    @Test
    fun `an operation still running after the wait is worth telling him about`() {
        assertTrue(LongOperationPolicy.worthNotifying(LongOperationPolicy.PROMOTE_AFTER_MILLIS))
        assertTrue(LongOperationPolicy.worthNotifying(60_000))
    }

    @Test
    fun `the title says what is running, and says something when it does not know`() {
        assertEquals("Copying to DCIM", LongOperationPolicy.title("Copying to DCIM", "Working"))
        assertEquals("Working", LongOperationPolicy.title(null, "Working"))
        assertEquals("Working", LongOperationPolicy.title("   ", "Working"))
    }

    @Test
    fun `the line under it is the progress, or a plain sentence when there is none`() {
        assertEquals(
            "42% - 4.2 MB of 10 MB",
            LongOperationPolicy.detail("42% - 4.2 MB of 10 MB", "still running"),
        )
        assertEquals("still running", LongOperationPolicy.detail(null, "still running"))
        assertEquals("still running", LongOperationPolicy.detail("", "still running"))
    }
}
