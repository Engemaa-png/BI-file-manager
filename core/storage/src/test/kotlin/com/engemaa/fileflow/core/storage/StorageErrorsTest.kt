package com.engemaa.fileflow.core.storage

import org.junit.Assert.assertTrue
import org.junit.Test

/** What a screen is told when a place cannot answer. */
class StorageErrorsTest {

    @Test
    fun `a place that stopped answering says so instead of saying nothing`() {
        val said = StorageErrors.messageFor(
            StorageException(StorageErrorKind.TIMEOUT, "The server stopped answering."),
        )

        assertTrue(said.isNotBlank())
        assertTrue(said.contains("server", ignoreCase = true))
    }

    @Test
    fun `a timeout with no wording of its own still gets a sentence`() {
        val said = StorageErrors.messageFor(StorageException(StorageErrorKind.TIMEOUT, ""))

        assertTrue(said.isNotBlank())
    }
}
