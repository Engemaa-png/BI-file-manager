package com.engemaa.fileflow.app

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.index.IndexFolder
import com.engemaa.fileflow.core.index.IndexFrequency
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexGroupRules
import com.engemaa.fileflow.core.index.IndexScope
import com.engemaa.fileflow.core.index.IndexScopeKind
import com.engemaa.fileflow.core.index.IndexState
import com.engemaa.fileflow.core.index.IndexUpdateMode
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.services.IndexBuildResult
import com.engemaa.fileflow.app.services.buildReportLine
import com.engemaa.fileflow.app.screens.defaultIndexName
import com.engemaa.fileflow.app.screens.describe
import com.engemaa.fileflow.feature.browser.ports.ListingAge

/**
 * What an index group says about itself, in all three languages.
 *
 * The group, its scope and its last build used to write their own sentences in English, and
 * the two enums that decide when it rebuilds carried their labels the same way. The sentences
 * are made in the app now, and this checks them where the language is a variable.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IndexWordsTest {

    private fun contextFor(language: String): Context {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(context.resources.configuration)
        config.setLocale(Locale(language))
        return context.createConfigurationContext(config)
    }

    private fun english() = contextFor("en")

    @Test
    fun `a scope says what it covers`() {
        val context = english()
        assertEquals(
            "Everything the app can reach",
            IndexScope(kind = IndexScopeKind.EVERYTHING).describe(context),
        )
        assertEquals(
            "2 folders",
            IndexScope(
                kind = IndexScopeKind.FOLDER,
                folders = listOf(
                    IndexFolder(id = "one", path = "Folder 1"),
                    IndexFolder(id = "two", path = "Folder 2"),
                ),
            ).describe(context),
        )
        // One folder is named by its own name, which is his, not the app's.
        assertEquals(
            "Documents",
            IndexScope(
                kind = IndexScopeKind.FOLDER,
                folders = listOf(IndexFolder(id = "d", path = "Docs/Documents")),
            ).describe(context),
        )
        assertEquals(
            "No folder chosen yet",
            IndexScope(kind = IndexScopeKind.FOLDER).describe(context),
        )
        assertEquals(
            "Only .epub, .pdf",
            IndexScope(kind = IndexScopeKind.EXTENSIONS, extensions = setOf("pdf", "epub"))
                .describe(context),
        )
    }

    @Test
    fun `the line above the results says how old the index is`() {
        val context = english()
        val now = 10L * 24L * 60L * 60L * 1000L
        val hour = 60L * 60L * 1000L

        assertEquals("No index yet", IndexState().describe(context, now))
        assertEquals(
            "42 items, built a moment ago",
            IndexState(builtAt = now - 1000L, entries = 42).describe(context, now),
        )
        assertEquals(
            "42 items, built 2 hours ago",
            IndexState(builtAt = now - 2 * hour, entries = 42).describe(context, now),
        )
        assertEquals(
            "7 items, built 3 days ago",
            IndexState(builtAt = now - 3 * 24 * hour, entries = 7).describe(context, now),
        )
    }

    @Test
    fun `a group says what it covers and when it rebuilds`() {
        val context = english()
        val manual = IndexGroup(
            id = "a",
            name = "Python files",
            scope = IndexScope(kind = IndexScopeKind.EXTENSIONS, extensions = setOf("py")),
        )
        val automatic = manual.copy(
            updateMode = IndexUpdateMode.AUTOMATIC,
            frequency = IndexFrequency.WEEKLY,
        )

        assertEquals("Only .py, rebuilt only when I ask", manual.describe(context))
        assertEquals("Only .py, rebuilt every week", automatic.describe(context))
    }

    @Test
    fun `the same lines are Arabic in an Arabic app`() {
        val arabic = contextFor("ar")
        val said = IndexGroup(
            id = "a",
            name = "Python files",
            scope = IndexScope(kind = IndexScopeKind.FOLDER, folders = listOf(IndexFolder(id = "f", path = "Folder 1"))),
            updateMode = IndexUpdateMode.AUTOMATIC,
            frequency = IndexFrequency.DAILY,
        ).describe(arabic)

        assertTrue("the Arabic name of the folder scope is used", said.contains(arabic.getString(R.string.index_rebuilt_daily)))
        assertNotEquals("nothing of the English sentence is left", said, "Folder 1, rebuilt every day")
    }

    @Test
    fun `a name problem is a reason the screen turns into words`() {
        val context = english()
        val existing = listOf(IndexGroup(id = "a", name = "Photos"))
        assertEquals(
            "There is already an index called photos",
            IndexGroupRules.NameProblem.TAKEN.describe(context, "photos"),
        )
        assertEquals(
            "Give the index a name",
            IndexGroupRules.NameProblem.BLANK.describe(context, ""),
        )
        // The reason itself carries no language, so the same value serves every screen.
        assertEquals(
            IndexGroupRules.NameProblem.TAKEN,
            IndexGroupRules.nameProblem("Photos", existing),
        )
    }

    @Test
    fun `a new group is named in the language the app speaks`() {
        assertEquals("Index 1", defaultIndexName(english(), emptyList()))
        // The word is Arabic; the digit is whatever that language writes, so it is the word
        // that is asserted rather than a digit this test would have to guess at.
        val arabicName = defaultIndexName(contextFor("ar"), emptyList())
        assertTrue("the default name is Arabic", arabicName.startsWith("فهرس"))
        assertNotEquals("Index 1", arabicName)
        // A group already called "Index 1" pushes the next one to 2, whatever the language.
        assertEquals(
            "Index 2",
            defaultIndexName(english(), listOf(IndexGroup(id = "a", name = "Index 1"))),
        )
    }

    @Test
    fun `a build reports what it did, counts and all`() {
        val context = english()
        val built = IndexBuildResult(
            entries = emptyList(),
            stoppedEarly = false,
            foldersSkipped = 2,
        )
        assertEquals(
            "Photos: 0 items, 2 folders could not be read",
            buildReportLine(context, IndexGroup(id = "a", name = "Photos"), built),
        )
    }

    @Test
    fun `a rebuild says what it added and what was already there`() {
        val context = english()
        val entries = (1..3).map { number ->
            com.engemaa.fileflow.core.index.IndexEntry(
                fileId = "f$number",
                providerId = "p",
                name = "file$number.jpg",
                folderId = "folder",
                path = "Folder/file$number.jpg",
                isDirectory = false,
                sizeBytes = 1L,
                modifiedAt = null,
            )
        }
        val rebuilt = IndexBuildResult(
            entries = entries,
            stoppedEarly = false,
            foldersSkipped = 0,
            newItems = 2,
            sameItems = 1,
        )
        assertEquals(
            "Photos: 3 items (2 new, 1 already there)",
            buildReportLine(context, IndexGroup(id = "a", name = "Photos"), rebuilt),
        )
        // A first build has nothing to compare with and says nothing about new or old.
        assertEquals(
            "Photos: 3 items",
            buildReportLine(
                context,
                IndexGroup(id = "a", name = "Photos"),
                rebuilt.copy(newItems = 0, sameItems = 0),
            ),
        )
    }

    @Test
    fun `how long ago something was read reads in the app language`() {
        val english = english()
        val now = 1_800_000_000_000L
        assertEquals(
            "a moment ago",
            com.engemaa.fileflow.feature.browser.ports.ListingAge.of(now - 20_000, now).let { com.engemaa.fileflow.feature.browser.ports.ListingAge.words(english, it) },
        )
        assertEquals(
            "12 minutes ago",
            com.engemaa.fileflow.feature.browser.ports.ListingAge.of(now - 12 * 60_000L, now)
                .let { com.engemaa.fileflow.feature.browser.ports.ListingAge.words(english, it) },
        )
        // The same instant in Arabic, from the Arabic resources rather than from the code.
        val arabic = contextFor("ar")
        val said = com.engemaa.fileflow.feature.browser.ports.ListingAge.words(
            arabic,
            com.engemaa.fileflow.feature.browser.ports.ListingAge.of(now - 12 * 60_000L, now),
        )
        // The number is written in whatever digits Arabic uses, so the check is against the
        // plural resource itself rather than against a guess at the glyph.
        assertEquals(
            arabic.resources.getQuantityString(
                com.engemaa.fileflow.feature.browser.R.plurals.age_minutes,
                12,
                12,
            ),
            said,
        )
    }

    @Test
    fun `the line above the list says how old it is, in Arabic`() {
        val arabic = contextFor("ar")
        val now = 1_800_000_000_000L
        val said = com.engemaa.fileflow.feature.browser.ports.ListingAge.notice(
            context = arabic,
            readAt = now - 12 * 60_000L,
            now = now,
            reading = false,
            failed = false,
        )
        assertTrue("the notice is Arabic", said.contains("يُعرض"))
        assertTrue("nothing of the English sentence is left", !said.contains("Showing what was"))
    }
}
