package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import com.engemaa.fileflow.app.read

/**
 * Reading what he typed into the repository field.
 *
 * Only owner and name are taken from it, and anything that is not exactly a GitHub
 * repository address is refused rather than guessed at.
 */
class TemplateRepositoryTest {

    @Test
    fun `the shapes a repository address comes in all read the same`() {
        val expected = TemplateRepository.Where("Engemaa-png", "catfe-templates")
        listOf(
            "Engemaa-png/catfe-templates",
            "https://github.com/Engemaa-png/catfe-templates",
            "https://github.com/Engemaa-png/catfe-templates/",
            "http://github.com/Engemaa-png/catfe-templates",
            "https://www.github.com/Engemaa-png/catfe-templates",
            "github.com/Engemaa-png/catfe-templates",
            "https://github.com/Engemaa-png/catfe-templates.git",
            "git@github.com:Engemaa-png/catfe-templates.git",
            "  https://github.com/Engemaa-png/catfe-templates  ",
        ).forEach { text ->
            assertEquals(text, expected, TemplateRepository.parse(text))
        }
    }

    @Test
    fun `the files it reads are at the root of that repository`() {
        val where = TemplateRepository.parse("Engemaa-png/catfe-templates")!!
        assertEquals("https://github.com/Engemaa-png/catfe-templates", where.page)
        assertEquals(
            "https://raw.githubusercontent.com/Engemaa-png/catfe-templates/HEAD/manifest.json",
            where.raw(TemplateRepository.MANIFEST),
        )
        assertEquals(
            "https://raw.githubusercontent.com/Engemaa-png/catfe-templates/HEAD/templates/old-apks.json",
            where.raw("templates/old-apks.json"),
        )
    }

    @Test
    fun `anything that is not a repository is refused`() {
        listOf(
            "",
            "   ",
            "catfe-templates",
            "Engemaa-png/catfe-templates/tree/main",
            "https://github.com/Engemaa-png",
            "https://example.com/Engemaa-png/catfe-templates",
            "https://github.com/Engemaa-png/catfe templates",
            "https://github.com/Engemaa-png/catfe-templates?tab=readme",
            "https://github.com/../catfe-templates",
            "https://github.com/Engemaa-png/..",
        ).forEach { text ->
            assertNull(text, TemplateRepository.parse(text))
        }
    }
}
