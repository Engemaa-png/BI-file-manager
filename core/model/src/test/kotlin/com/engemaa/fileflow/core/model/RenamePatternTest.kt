package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rename language, as he wrote it down.
 *
 * Two rules carry most of the weight: a pattern that does not parse must say where it went
 * wrong and rename nothing, and a brace is syntax unless a backslash says otherwise.
 */
class RenamePatternTest {

    private fun file(name: String, directory: Boolean = false) = StorageFile(
        id = name,
        name = name,
        parentId = "root",
        isDirectory = directory,
        size = 10L,
        modifiedAt = 0L,
        mimeType = null,
        providerId = "device",
    )

    private fun text(value: String?) = RenamePattern.TextOf { value }

    private fun name(
        pattern: String,
        file: StorageFile = file("holiday.png"),
        counter: Long = 1,
        padding: Int = 1,
        body: String? = null,
    ): String {
        val compiled = RenamePattern.parse(pattern).getOrThrow()
        val built = RenamePattern.build(compiled, file, counter, padding, text(body))
        assertNull(built.problem)
        return built.text
    }

    @Test
    fun `the old placeholders still mean what they meant`() {
        assertEquals("trip holiday", name("trip {name}"))
        assertEquals("holiday 1", name("{name} {n}"))
        assertEquals("holiday.png", name("{fullname}"))
        assertEquals("png", name("{ext}"))
    }

    @Test
    fun `a backslash makes a brace literal`() {
        assertEquals("{holiday}", name("\\{{name}\\}"))
        assertEquals("a {b", name("a \\{b"))
    }

    @Test
    fun `text and numbers mix with plus`() {
        assertEquals("note 3", name("note {1+2}"))
        assertEquals("v2", name("v{3-1}"))
        assertEquals("a b", name("{'a' + ' ' + 'b'}"))
        assertEquals("n5", name("{'n' + 5}"))
    }

    @Test
    fun `the letters commands do what they say`() {
        assertEquals("HOLIDAY", name("{Upper(name)}"))
        assertEquals("holiday", name("{Lower('HOLIDAY')}"))
        assertEquals("Holiday", name("{Capitalize(name)}"))
        // His spelling, accepted as well as the correct one.
        assertEquals("Holiday", name("{Cabtialize(name)}"))
        assertEquals("yadiloh", name("{Reverse(name)}"))
        assertEquals("7", name("{Len(name)}"))
        assertEquals("holiday", name("{Trim(' holiday ')}"))
        assertEquals("ababab", name("{Repeat('ab', 3)}"))
        assertEquals("hello", name("{Replace('hella', 'a', 'o')}"))
    }

    @Test
    fun `a counter can be filled with zeroes`() {
        assertEquals("007", name("{Pad(n, 3)}", counter = 7))
    }

    @Test
    fun `Num counts a character, a piece of text, or the words`() {
        val subject = file("holiday in holland.txt")
        assertEquals("3", name("{Num('l')}", file = subject))
        assertEquals("2", name("{Num('hol')}", file = subject))
        assertEquals("3", name("{Num()}", file = subject))
    }

    @Test
    fun `Type says the kind, and nl says how many lines`() {
        assertEquals("png", name("{Type}"))
        assertEquals("folder", name("{Type}", file = file("Photos", directory = true)))
        assertEquals("3", name("{nl}", body = "one\ntwo\nthree"))
    }

    @Test
    fun `a line and a word of it come out of the file`() {
        val body = "shopping list\nmilk and bread"
        assertEquals("shopping list", name("{line[1]}", body = body))
        assertEquals("milk", name("{line[2][1]}", body = body))
        assertEquals("bread", name("{line[2][3]}", body = body))
    }

    @Test
    fun `his own mixed example works`() {
        val built = name(
            "File {n} -> {nl} --- {Upper(line[1][1])}",
            body = "first line here\nsecond",
        )
        assertEquals("File 1 -> 2 --- FIRST", built)
    }

    @Test
    fun `a counter can be multiplied, which is what he wrote`() {
        // "ler-for-me {n*2}" is his own pattern: it was refused as a block holding more than
        // one expression, because the language had no product.
        assertEquals("ler-for-me 2", name("ler-for-me {n*2}", file("learning_profile.md")))
        assertEquals("ler-for-me 6", name("ler-for-me {n*2}", file("a.md"), counter = 3))
    }

    @Test
    fun `multiplication binds tighter than addition`() {
        assertEquals("3", name("{n+1*2}"))
        assertEquals("4", name("{(n+1)*2}"))
        assertEquals("6", name("{(n+1)*2}", counter = 2))
        assertEquals("4", name("{n*2+2}"))
    }

    @Test
    fun `division and the arithmetic signs work too`() {
        assertEquals("4", name("{n/2}", counter = 8))
        assertEquals("3", name("{n/2}", counter = 7))
        assertEquals("8", name("{n\u00d72}", counter = 4))
        assertEquals("2", name("{n\u00f72}", counter = 4))
    }

    @Test
    fun `only numbers multiply, and nothing divides by zero`() {
        val compiled = RenamePattern.parse("{name*2}").getOrThrow()
        val built = RenamePattern.build(compiled, file("holiday.png"), 1, 1, text(null))
        assertNotNull(built.problem)
        val zero = RenamePattern.parse("{n/0}").getOrThrow()
        assertNotNull(RenamePattern.build(zero, file("holiday.png"), 1, 1, text(null)).problem)
    }

    @Test
    fun `an unclosed brace is refused and says where`() {
        val failure = RenamePattern.parse("a {name").exceptionOrNull()
        val problem = (failure as PatternRefused).problem
        assertTrue(problem is PatternProblem.BraceNotClosed)
        assertEquals("a {name".length, problem.position)
    }

    @Test
    fun `an unknown command is refused rather than written into a name`() {
        val failure = RenamePattern.parse("{Shout(name)}").exceptionOrNull()
        assertEquals(
            PatternProblem.NoSuchFunction(1, "Shout"),
            (failure as PatternRefused).problem,
        )
    }

    @Test
    fun `a command with the wrong number of values is refused`() {
        val failure = RenamePattern.parse("{Upper(name, name)}").exceptionOrNull()
        assertEquals(
            PatternProblem.WrongValueCount(1, "Upper", 1, 2),
            (failure as PatternRefused).problem,
        )
    }

    @Test
    fun `a closing brace with nothing open is refused`() {
        val failure = RenamePattern.parse("a } b").exceptionOrNull()
        assertEquals(
            PatternProblem.StrayCloseBrace(2),
            (failure as PatternRefused).problem,
        )
    }

    @Test
    fun `a line past the end of the file is refused for that file`() {
        val compiled = RenamePattern.parse("{line[9]}").getOrThrow()
        val built = RenamePattern.build(compiled, file("a.txt"), 1, 1, text("one\ntwo"))
        assertEquals(PatternProblem.LineOutOfRange(wanted = 9, lines = 2), built.problem)
    }

    @Test
    fun `a word past the end of a line is refused`() {
        val compiled = RenamePattern.parse("{line[1][4]}").getOrThrow()
        val built = RenamePattern.build(compiled, file("a.txt"), 1, 1, text("one two"))
        assertEquals(
            PatternProblem.WordOutOfRange(line = 1, word = 4, words = 2),
            built.problem,
        )
    }

    @Test
    fun `subtracting text is refused instead of doing something odd`() {
        val compiled = RenamePattern.parse("{name - 1}").getOrThrow()
        val built = RenamePattern.build(compiled, file("a.txt"), 1, 1, text(null))
        assertNotNull(built.problem)
    }

    @Test
    fun `a pattern that reads lines says so, so nothing is read for a plain one`() {
        assertTrue(RenamePattern.parse("{line[1]}").getOrThrow().readsText)
        assertTrue(!RenamePattern.parse("{name} {n}").getOrThrow().readsText)
    }
}
