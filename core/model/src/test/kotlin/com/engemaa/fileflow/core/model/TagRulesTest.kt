package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.back

class TagRulesTest {

    private fun file(name: String, provider: String = "filesystem") = StorageFile(
        id = "id-" + name,
        name = name,
        parentId = "root",
        isDirectory = false,
        size = null,
        modifiedAt = null,
        mimeType = null,
        providerId = provider,
    )

    @Test
    fun `a tag is trimmed and its inner spaces squeezed`() {
        assertEquals("work notes", TagRules.normalize("  work   notes "))
    }

    @Test
    fun `a tag with a slash or nothing in it is refused`() {
        assertFalse(TagRules.isValid(""))
        assertFalse(TagRules.isValid("   "))
        assertFalse(TagRules.isValid("a/b"))
        assertFalse(TagRules.isValid("x".repeat(TagRules.MAX_LENGTH + 1)))
        assertTrue(TagRules.isValid("work"))
        assertTrue(TagRules.isValid("x".repeat(TagRules.MAX_LENGTH)))
    }

    @Test
    fun `only the items carrying the tag come back`() {
        val tagged = file("report.pdf")
        val other = file("notes.txt")
        val assignment = TagAssignment(
            byItem = mapOf(TagRules.key("filesystem", tagged.id) to setOf("work")),
        )

        val filtered = TagRules.withTag(listOf(tagged, other), assignment, "work")

        assertEquals(listOf("report.pdf"), filtered.map { it.name })
    }

    @Test
    fun `the tag match ignores case`() {
        val tagged = file("report.pdf")
        val assignment = TagAssignment(
            byItem = mapOf(TagRules.key("filesystem", tagged.id) to setOf("Work")),
        )

        assertEquals(1, TagRules.withTag(listOf(tagged), assignment, "work").size)
    }

    @Test
    fun `tags from another provider do not follow the same id`() {
        val assignment = TagAssignment(
            byItem = mapOf(TagRules.key("saf", "id-report.pdf") to setOf("work")),
        )

        assertTrue(assignment.tagsFor("filesystem", "id-report.pdf").isEmpty())
        assertEquals(setOf("work"), assignment.tagsFor("saf", "id-report.pdf"))
    }

    @Test
    fun `the tag list is distinct and sorted`() {
        val assignment = TagAssignment(
            byItem = mapOf(
                "a" to setOf("work", "urgent"),
                "b" to setOf("work"),
                "c" to setOf("Archive"),
            ),
        )

        assertEquals(listOf("Archive", "urgent", "work"), assignment.allTags)
    }
}
