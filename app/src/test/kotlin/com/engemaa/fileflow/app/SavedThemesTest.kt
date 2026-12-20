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

    /**
     * Every part of the theme, kept and read back.
     *
     * He said a kept theme came back as a name and nothing else. The store is written by
     * hand, one key per field, so a field that is written but never read (or the other way
     * round) is exactly how a theme loses its colours without anything looking broken. This
     * one names every field the theme has, so adding a field and forgetting the store fails
     * here rather than on his phone.
     */
    @Test
    fun `a kept theme brings back every colour it had`() {
        val whole = SavedTheme(
            name = "Everything",
            settings = ThemeSettings(
                mode = ThemeMode.LIGHT,
                accentSeed = 0xFF203040.toInt(),
                backgroundUri = "content://pictures/9",
                backgroundDim = 0.25f,
                surfaceTint = 0xFF010203.toInt(),
                textColour = 0xFF040506.toInt(),
                typeface = AppTypeface.SERIF,
                panelAlpha = 0.55f,
                menuSurface = 0xFF070809.toInt(),
                menuText = 0xFF0A0B0C.toInt(),
                settingsSurface = 0xFF0D0E0F.toInt(),
                settingsText = 0xFF101112.toInt(),
                backgroundColour = 0xFF131415.toInt(),
                frameSurface = 0xFF161718.toInt(),
                separatorColour = 0xFF191A1B.toInt(),
                textWeight = AppTextWeight.LIGHT,
                folderColour = 0xFF1C1D1E.toInt(),
                toolsSurface = 0xFF1F2021.toInt(),
                historyCopy = 0xFF222324.toInt(),
                historyDelete = 0xFF252627.toInt(),
                historyMove = 0xFF28292A.toInt(),
                historyRename = 0xFF2B2C2D.toInt(),
                historyUnpacked = 0xFF2E2F30.toInt(),
                historyPacked = 0xFF313233.toInt(),
                historyOther = 0xFF343536.toInt(),
            ),
        )
        val back = SavedThemesStore.decode(SavedThemesStore.encode(listOf(whole)))
        assertEquals(listOf(whole), back)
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
