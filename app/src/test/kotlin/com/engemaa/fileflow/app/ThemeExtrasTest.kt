package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.model.AppTextWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The parts of the theme he asked for: the background, the frame, the separators, the weight
 * of the letters, the folders' colour and the Tools sheet.
 *
 * Each is remembered on its own and can be taken away again, and taking one away must leave
 * the rest as they were: a colour that cannot be cleared is a colour he is stuck with.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemeExtrasTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `the new choices are remembered`() {
        val store = ThemeStore(context)
        val background = 0xFF102030.toInt()
        val frame = 0xFF405060.toInt()
        val separator = 0xFF708090.toInt()
        val folder = 0xFFA05020.toInt()
        val tools = 0xFF2050A0.toInt()

        store.save(
            store.settings().copy(
                backgroundColour = background,
                frameSurface = frame,
                separatorColour = separator,
                textWeight = AppTextWeight.BOLD,
                folderColour = folder,
                toolsSurface = tools,
            ),
        )

        val after = ThemeStore(context).settings()
        assertEquals(background, after.backgroundColour)
        assertEquals(frame, after.frameSurface)
        assertEquals(separator, after.separatorColour)
        assertEquals(AppTextWeight.BOLD, after.textWeight)
        assertEquals(folder, after.folderColour)
        assertEquals(tools, after.toolsSurface)
    }

    @Test
    fun `a fresh theme keeps the app's own colours and the normal weight`() {
        val settings = ThemeStore(context).settings()
        assertNull(settings.backgroundColour)
        assertNull(settings.frameSurface)
        assertNull(settings.separatorColour)
        assertNull(settings.folderColour)
        assertNull(settings.toolsSurface)
        assertEquals(AppTextWeight.NORMAL, settings.textWeight)
    }

    @Test
    fun `every new colour can be taken away again`() {
        val store = ThemeStore(context)
        store.save(
            store.settings().copy(
                backgroundColour = 0xFF102030.toInt(),
                frameSurface = 0xFF405060.toInt(),
                separatorColour = 0xFF708090.toInt(),
                folderColour = 0xFFA05020.toInt(),
                toolsSurface = 0xFF2050A0.toInt(),
            ),
        )

        store.save(
            store.settings().copy(
                backgroundColour = null,
                frameSurface = null,
                separatorColour = null,
                folderColour = null,
                toolsSurface = null,
            ),
        )

        val after = ThemeStore(context).settings()
        assertNull(after.backgroundColour)
        assertNull(after.frameSurface)
        assertNull(after.separatorColour)
        assertNull(after.folderColour)
        assertNull(after.toolsSurface)
    }
}
