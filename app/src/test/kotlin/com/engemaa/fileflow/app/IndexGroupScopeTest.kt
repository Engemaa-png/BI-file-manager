package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.index.IndexFrequency
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexScope
import com.engemaa.fileflow.core.index.IndexScopeKind
import com.engemaa.fileflow.core.index.IndexUpdateMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.data.IndexGroupScope

class IndexGroupScopeTest {

    private fun group(
        name: String = "Work",
        scope: IndexScope = IndexScope(),
        frequency: IndexFrequency = IndexFrequency.DAILY,
    ) = IndexGroup(
        id = "g1",
        name = name,
        scope = scope,
        updateMode = IndexUpdateMode.AUTOMATIC,
        frequency = frequency,
    )

    @Test
    fun `a new group has nothing to clear`() {
        assertFalse(IndexGroupScope.needsClearing(null, group()))
    }

    @Test
    fun `a renamed group keeps what it holds`() {
        assertFalse(IndexGroupScope.needsClearing(group(), group(name = "Home")))
    }

    @Test
    fun `a different schedule keeps what it holds`() {
        assertFalse(
            IndexGroupScope.needsClearing(group(), group(frequency = IndexFrequency.HOURLY)),
        )
    }

    @Test
    fun `a changed scope empties what it holds`() {
        val before = group()
        val after = group(scope = IndexScope(kind = IndexScopeKind.EXTENSIONS, extensions = setOf("pdf")))
        assertTrue(IndexGroupScope.needsClearing(before, after))
    }
}
