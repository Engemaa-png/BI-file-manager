package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.automation.AutomationCapabilities
import com.engemaa.fileflow.core.automation.ActionIds
import com.engemaa.fileflow.core.automation.ActionProblem
import com.engemaa.fileflow.core.automation.AutomationRules
import com.engemaa.fileflow.core.automation.RuleProblem
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AutomationTransfer
import com.engemaa.fileflow.app.automation.TemplateManifest

/**
 * The starter templates this repository offers, read the way the app reads a repository.
 *
 * These are the files a phone will really fetch when he names this repository, so they are
 * read here through the same two readers the app uses: the manifest, and then each template
 * as a rule file. A template that this build would refuse is a broken template, not a test
 * problem, and the test says which one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositoryStarterTemplatesTest {

    /** The repository root, found from wherever the tests are run. */
    private val root: File = generateSequence(File(".").absoluteFile) { it.parentFile }
        .firstOrNull { File(it, "manifest.json").isFile }
        ?: error("manifest.json not found above " + File(".").absolutePath)

    private fun read(path: String): String = File(root, path).readText()

    @Test
    fun `the manifest this repository holds is one the app can read`() {
        val manifest = TemplateManifest.read(read("manifest.json"))

        assertEquals(null, manifest.whole)
        assertTrue(manifest.refused.toString(), manifest.refused.isEmpty())
        assertEquals(3, manifest.entries.size)
        assertEquals(
            listOf("starter-old-apks", "starter-big-files", "starter-screenshots"),
            manifest.entries.map { it.id },
        )
    }

    @Test
    fun `every starter template is a rule this build can read, switched off and unchecked`() {
        val manifest = TemplateManifest.read(read("manifest.json"))
        manifest.entries.forEach { entry ->
            val imported = AutomationTransfer.import(read(entry.file))
            assertEquals(entry.name + ": " + imported.refused, 1, imported.rules.size)
            val rule = imported.rules.first()
            assertFalse(entry.name + " arrives switched on", rule.enabled)
            assertTrue(entry.name + " should still need a dry run", rule.needsDryRun)
            assertEquals(entry.name, rule.name)
        }
    }

    @Test
    fun `each starter template says what it needs, and this build has it`() {
        val manifest = TemplateManifest.read(read("manifest.json"))
        manifest.entries.forEach { entry ->
            assertTrue(entry.name + " says nothing about what it needs", entry.requires.isNotEmpty())
            assertEquals(emptyList<String>(), AutomationCapabilities.missing(entry.requires))
        }
    }

    @Test
    fun `the one template that asks for a folder says so instead of guessing`() {
        val manifest = TemplateManifest.read(read("manifest.json"))
        val problems = manifest.entries.associate { entry ->
            entry.id to AutomationRules.problems(AutomationTransfer.import(read(entry.file)).rules.first())
        }

        // The two that can run as they come have nothing wrong with them.
        assertEquals(emptyList<RuleProblem>(), problems["starter-old-apks"])
        assertEquals(emptyList<RuleProblem>(), problems["starter-big-files"])
        // The screenshots one asks for a destination, which is the honest thing to do.
        val screenshots = problems["starter-screenshots"].orEmpty()
        assertEquals(1, screenshots.size)
        assertEquals(
            RuleProblem.BadAction(
                ActionIds.MOVE_TO,
                ActionProblem.FieldEmpty(ActionIds.DESTINATION),
            ),
            screenshots.first(),
        )
    }
}
