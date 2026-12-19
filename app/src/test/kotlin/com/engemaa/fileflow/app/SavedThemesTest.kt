package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.model.AppTextWeight
import com.engemaa.fileflow.core.model.AppTypeface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The themes he keeps by name, as data.
 *
 * Two things have to hold: a theme that goes into the preferences file comes back with the
 * same colours, and a restore from an older backup never takes a theme he named after it.
 */
class SavedThemesTest {

    private fun theme(name: String, accent: Int) = SavedTheme(
        name = name,
        settings = ThemeSettings(
            mode = ThemeMode.DARK,
            accentSeed = accent,
            surfaceTint = 0xFF112233.toInt(),
            textColour = 0xFFEEDDCC.toInt(),
            typeface = AppTypeface.MONO,
            textWeight = AppTextWeight.BOLD,
            panelAlpha = 0.9f,
            folderColour = 0xFF445566.toInt(),
            backgroundUri = "content://pictures/1",
        ),
    )

    @Test
    fun `a kept theme comes back as it went in`() {
        val kept = listOf(theme("Night work", 0xFF102030.toInt()), theme("Peach", 0xFFCC8855.toInt()))
        val back = SavedThemesStore.decode(SavedThemesStore.encode(kept))
        assertEquals(kept, back)
    }

    @Test
    fun `a theme without a colour keeps the absence`() {
        val plain = SavedTheme("Plain", ThemeSettings(textColour = null, surfaceTint = null))
        val back = SavedThemesStore.decode(SavedThemesStore.encode(listOf(plain)))
        assertEquals(null, back.single().settings.textColour)
        assertEquals(null, back.single().settings.surfaceTint)
    }

    @Test
    fun `a restore adds what is missing and keeps what he named`() {
        val here = listOf(theme("Night work", 0xFF111111.toInt()))
        val fromBackup = listOf(
            theme("Night work", 0xFF222222.toInt()),
            theme("Old peach", 0xFF333333.toInt()),
        )
        val merged = SavedThemesStore.merge(here, fromBackup)
        assertEquals(listOf("Night work", "Old peach"), merged.map { it.name })
        // His own Night work is untouched: the backup filled in a name, not a colour.
        assertEquals(0xFF111111.toInt(), merged.first().settings.accentSeed)
    }

    @Test
    fun `a name is matched without case, so a restore does not double it`() {
        val merged = SavedThemesStore.merge(
            here = listOf(theme("night work", 0xFF111111.toInt())),
            fromBackup = listOf(theme("Night Work", 0xFF222222.toInt())),
        )
        assertEquals(1, merged.size)
    }

    @Test
    fun `nothing kept and nothing restored is an empty list, not a crash`() {
        assertTrue(SavedThemesStore.decode(null).isEmpty())
        assertTrue(SavedThemesStore.decode("not json").isEmpty())
        assertTrue(SavedThemesStore.merge(emptyList(), emptyList()).isEmpty())
    }
}
