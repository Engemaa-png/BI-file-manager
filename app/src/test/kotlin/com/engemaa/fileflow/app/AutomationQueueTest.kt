package com.engemaa.fileflow.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.automation.AutomationQueue

/**
 * The waiting list.
 *
 * A rule that waits for another must be visible as waiting, otherwise a rule that
 * has not run yet is indistinguishable from one that failed to run at all.
 */
class AutomationQueueTest {

    @Test
    fun `the queue says which rule holds the gate and which one is behind it`() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()

        val first = async {
            AutomationQueue.run("first rule") {
                started.complete(Unit)
                release.await()
            }
        }
        started.await()

        val second = async {
            AutomationQueue.run("second rule") { 2 }
        }
        // The second run is behind the gate, and says so while it waits.
        withTimeout(5_000) {
            while (AutomationQueue.state.value.waiting.isEmpty()) kotlinx.coroutines.delay(10)
        }
        assertEquals("first rule", AutomationQueue.state.value.running)
        assertEquals(listOf("second rule"), AutomationQueue.state.value.waiting)

        release.complete(Unit)
        first.await()
        assertEquals(2, second.await())

        // Both done: nothing running, nothing waiting.
        withTimeout(5_000) {
            while (AutomationQueue.state.value.busy) kotlinx.coroutines.delay(10)
        }
        assertNull(AutomationQueue.state.value.running)
        assertTrue(AutomationQueue.state.value.waiting.isEmpty())
    }
}
