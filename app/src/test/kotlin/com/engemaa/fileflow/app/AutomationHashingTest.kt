package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.automation.AutomationFile
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.engemaa.fileflow.app.automation.contentHashOf

/**
 * The hash a contents condition compares against.
 *
 * The same bytes in two files hash the same, and a file that cannot be read has no
 * hash at all rather than a guessed one.
 */
class AutomationHashingTest {

    @org.junit.Rule
    @JvmField
    val folder = TemporaryFolder()

    private fun entry(file: File) = AutomationFile(
        id = file.absolutePath,
        name = file.name,
        folderPath = file.parentFile!!.absolutePath,
        size = file.length(),
    )

    @Test
    fun `the same bytes hash the same and different bytes do not`() {
        val one = folder.newFile("one.bin").apply { writeText("catfe") }
        val two = folder.newFile("two.bin").apply { writeText("catfe") }
        val other = folder.newFile("other.bin").apply { writeText("something else") }

        val hash = contentHashOf(entry(one))

        assertEquals(64, hash!!.length)
        assertEquals(hash, contentHashOf(entry(two)))
        assertEquals(false, hash == contentHashOf(entry(other)))
    }

    @Test
    fun `a file that is not there has no hash`() {
        val missing = File(folder.root, "gone.bin")
        assertNull(contentHashOf(entry(missing)))
    }
}
