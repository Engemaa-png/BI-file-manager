package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.RedoRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The five minutes an undo can be taken back in.
 *
 * He asked for five minutes to redo. The window is a rule of its own so the answer does not
 * depend on when a screen happened to be drawn.
 */
class RedoWindowTest {

    private val undoneAt = 1_000_000L

    @Test
    fun `just after the undo it can be redone`() {
        assertTrue(RedoRules.canRedo(undoneAt, undoneAt))
        assertTrue(RedoRules.canRedo(undoneAt, undoneAt + 4 * 60 * 1000L))
    }

    @Test
    fun `five minutes after it, it cannot`() {
        assertTrue(RedoRules.canRedo(undoneAt, undoneAt + RedoRules.WINDOW_MILLIS))
        assertFalse(RedoRules.canRedo(undoneAt, undoneAt + RedoRules.WINDOW_MILLIS + 1))
    }

    @Test
    fun `a clock that has gone backwards does not open the window`() {
        assertFalse(RedoRules.canRedo(undoneAt, undoneAt - 1))
    }
}
