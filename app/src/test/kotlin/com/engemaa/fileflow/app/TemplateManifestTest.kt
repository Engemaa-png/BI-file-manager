package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.automation.AutomationRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.TemplateManifest
import com.engemaa.fileflow.app.automation.TemplateProblem

/**
 * A manifest from a repository is something from outside.
 *
 * A bad entry costs that entry and nothing else, a file path that leaves the repository is
 * refused, and a template written for a rule shape this build does not have is refused with
 * the reason rather than half read.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TemplateManifestTest {

    private fun manifest(vararg entries: String) =
        """{"format":1,"templates":[""" + entries.joinToString(",") + "]}"

    private fun entry(
        id: String = "old-apks",
        name: String = "Old APKs",
        file: String = "templates/old-apks.json",
        schema: Int = AutomationRule.SCHEMA_VERSION,
    ) = """{"id":"$id","name":"$name","summary":"APKs into the bin","category":"Storage",
        "version":3,"file":"$file","schemaVersion":$schema,"minAppVersion":"0.1.0"}"""

    @Test
    fun `a good manifest lists what it offers`() {
        val read = TemplateManifest.read(manifest(entry()))

        assertEquals(1, read.entries.size)
        assertTrue(read.refused.isEmpty())
        assertEquals("Old APKs", read.entries.first().name)
        assertEquals(3, read.entries.first().version)
        assertEquals("templates/old-apks.json", read.entries.first().file)
        assertEquals("Storage", read.entries.first().category)
    }

    @Test
    fun `one bad entry does not hide the rest`() {
        val read = TemplateManifest.read(
            manifest(entry(), """{"id":"broken"}""", entry(id = "two", name = "Second")),
        )

        assertEquals(listOf("Old APKs", "Second"), read.entries.map { it.name })
        assertEquals(1, read.refused.size)
    }

    @Test
    fun `a file outside the repository is refused`() {
        val read = TemplateManifest.read(
            manifest(entry(file = "../../secret.json"), entry(id = "b", name = "B", file = "/etc/x")),
        )

        assertTrue(read.entries.isEmpty())
        assertEquals(2, read.refused.size)
        assertTrue(read.refused.first() is TemplateProblem.EntryOutsideRepository)
    }

    @Test
    fun `a template for a newer rule shape says so`() {
        val read = TemplateManifest.read(
            manifest(entry(schema = AutomationRule.SCHEMA_VERSION + 1)),
        )

        assertTrue(read.entries.isEmpty())
        assertTrue(read.refused.first() is TemplateProblem.EntryFromNewerBuild)
    }

    @Test
    fun `a template for an older rule shape says so`() {
        val read = TemplateManifest.read(manifest(entry(schema = 0)))

        assertTrue(read.entries.isEmpty())
        // A schema of 0 means the entry says nothing about its shape at all.
        assertEquals(
            TemplateProblem.EntryNoShape("Old APKs"),
            read.refused.first(),
        )
    }

    @Test
    fun `a template that needs a capability this build lacks is refused by name`() {
        val needs = """{"id":"cloud","name":"Cloud backup","summary":"","category":"Other",
            "version":1,"file":"templates/cloud.json","schemaVersion":1,
            "requires":["hash","cloudUpload"]}"""

        val read = TemplateManifest.read(manifest(needs, entry()))

        assertEquals(listOf("Old APKs"), read.entries.map { it.name })
        assertEquals(1, read.refused.size)
        assertTrue(
            (read.refused.first() as TemplateProblem.EntryNeedsCapabilities)
                .needs.contains("cloudUpload"),
        )
    }

    @Test
    fun `a manifest from a newer build is refused whole`() {
        val read = TemplateManifest.read("""{"format":9,"templates":[]}""")

        assertEquals(null, read.entries.firstOrNull())
        assertEquals(TemplateProblem.ManifestFromNewerBuild, read.whole)
    }

    @Test
    fun `something that is not a manifest is refused rather than guessed at`() {
        assertEquals(TemplateProblem.NotAManifest, TemplateManifest.read("<html>404</html>").whole)
        assertEquals(TemplateProblem.NoTemplates, TemplateManifest.read("""{"format":1}""").whole)
        assertEquals(TemplateProblem.NoFormat, TemplateManifest.read("""{"templates":[]}""").whole)
    }
}
