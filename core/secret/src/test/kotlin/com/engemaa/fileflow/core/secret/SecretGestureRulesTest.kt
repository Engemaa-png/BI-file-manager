package com.engemaa.fileflow.core.secret

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One gesture per folder, and only that one.
 *
 * He named three ways in and picks one when he hides a folder. The others must do nothing,
 * or the gesture stops being a secret.
 */
class SecretGestureRulesTest {

    private fun folder(gesture: SecretGesture, tap: String? = null) = SecretFolder(
        id = "s",
        name = "Private",
        originalPath = "/storage/emulated/0/Private",
        originalName = "Private",
        passphraseHash = "h",
        salt = "s",
        gesture = gesture,
        tapFileName = tap,
    )

    @Test
    fun `a folder set to open at the top opens at the top only`() {
        val hidden = folder(SecretGesture.TOP)
        assertTrue(SecretGestureRules.opens(hidden, SecretGesture.TOP))
        assertFalse(SecretGestureRules.opens(hidden, SecretGesture.BOTTOM))
        assertFalse(SecretGestureRules.opens(hidden, SecretGesture.DOUBLE_TAP, "a.txt"))
    }

    @Test
    fun `a folder set to open at the bottom opens at the bottom only`() {
        val hidden = folder(SecretGesture.BOTTOM)
        assertTrue(SecretGestureRules.opens(hidden, SecretGesture.BOTTOM))
        assertFalse(SecretGestureRules.opens(hidden, SecretGesture.TOP))
    }

    @Test
    fun `a double tap opens only on the file he chose`() {
        val hidden = folder(SecretGesture.DOUBLE_TAP, tap = "notes.txt")
        assertTrue(SecretGestureRules.opens(hidden, SecretGesture.DOUBLE_TAP, "notes.txt"))
        assertFalse(SecretGestureRules.opens(hidden, SecretGesture.DOUBLE_TAP, "other.txt"))
        assertFalse(SecretGestureRules.opens(hidden, SecretGesture.DOUBLE_TAP, null))
        assertFalse(SecretGestureRules.opens(hidden, SecretGesture.TOP))
    }
}
