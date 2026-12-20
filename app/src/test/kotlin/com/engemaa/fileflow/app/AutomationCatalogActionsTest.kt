package com.engemaa.fileflow.app

import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.CopyMemory
import com.engemaa.fileflow.core.automation.TextComparison
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AppCatalog
import com.engemaa.fileflow.app.automation.AutomationRunner
import com.engemaa.fileflow.app.automation.CopyMemoryStore
import com.engemaa.fileflow.app.data.CollectionStore
import com.engemaa.fileflow.app.data.FavouritesStore
import com.engemaa.fileflow.app.data.TagStore
import com.engemaa.fileflow.core.automation.RefusalReason
import com.engemaa.fileflow.core.automation.RunOutcome

/**
 * A rule that marks files instead of touching them.
 *
 * The tag, favourite and collection actions go through the app's real stores, so
 * this checks what he will actually see: the tag on the file in the browser, the
 * entry in the favourites list, and the collection made when it was not there.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationCatalogActionsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private class Memory : CopyMemoryStore {
        override fun memory(): CopyMemory = CopyMemory()
        override fun saveMemory(memory: CopyMemory) = Unit
    }

    private fun rule(watch: File, actions: List<com.engemaa.fileflow.core.automation.AutomationAction>) =
        AutomationRule(
            id = "rule-1",
            name = "Mark them",
            folders = listOf(watch.absolutePath),
            blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "txt")))),
            actions = actions,
        )

    @Test
    fun `a tag lands on the file and can be read back from the tag store`() = runBlocking {
        val source = folder.newFolder("source")
        val file = File(source, "note.txt").apply { writeText("hello") }

        val result = AutomationRunner(
            Memory(),
            catalog = AppCatalog(context),
        ).run(rule(source, listOf(Actions.addTag("to-review"))))

        assertEquals(1, result.changed)
        val tags = TagStore(context).assignment()
            .tagsFor("filesystem", file.absolutePath)
        assertTrue(tags.any { it.equals("to-review", ignoreCase = true) })
    }

    @Test
    fun `a favourite and a collection are made once and hold the file`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "one.txt").writeText("one")
        File(source, "two.txt").writeText("two")

        val result = AutomationRunner(
            Memory(),
            catalog = AppCatalog(context),
        ).run(
            rule(
                source,
                listOf(
                    Actions.addToFavourites(),
                    Actions.addToCollection("Old invoices"),
                ),
            ),
        )

        assertEquals(4, result.changed)
        val favourites = FavouritesStore(context).all()
        assertEquals(2, favourites.size)
        assertTrue(favourites.all { it.providerId == "filesystem" })

        val collections = CollectionStore(context).all()
        assertEquals(1, collections.size)
        assertEquals("Old invoices", collections.single().name)
        assertEquals(2, collections.single().entries.size)
    }

    @Test
    fun `a rule cannot take a tag away, only add one`() {
        // The action list has no removal at all: a rule that could clear a tag would be
        // able to undo work he did by hand without him asking.
        val removal = com.engemaa.fileflow.core.automation.ActionRegistry.all
            .filter { spec -> spec.id.contains("remove", ignoreCase = true) }
        assertTrue(removal.isEmpty())
    }

    @Test
    fun `a blank tag is refused with a reason rather than silently doing nothing`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "note.txt").writeText("hello")

        val result = AutomationRunner(Memory(), catalog = AppCatalog(context))
            .run(rule(source, listOf(Actions.addTag("   "))))

        assertEquals(0, result.changed)
        assertEquals(1, result.refused)
        assertEquals(
            RunOutcome.Refused(RefusalReason.CollectionNoName),
            result.changes.single().outcome,
        )
        assertTrue(TagStore(context).assignment().tagsFor("filesystem", "").isEmpty())
    }
}

// The runner is internal, so its ABI is invisible to Gradle: a change to its constructor needs a real edit here to recompile.
