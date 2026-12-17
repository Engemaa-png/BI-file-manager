package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.model.LoggedEntry
import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.model.LoggedOperationKind
import com.engemaa.fileflow.core.model.OperationLogRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.data.OperationHistoryStore

/**
 * What the history keeps, and what it refuses to keep.
 *
 * The two choices on the page have to be more than a switch: turning recording off must not
 * throw away what is already there, and shortening the list has to drop the oldest now
 * rather than at the next operation.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HistorySettingsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var store: OperationHistoryStore

    private fun operation(number: Int) = LoggedOperation(
        id = "op-" + number,
        kind = LoggedOperationKind.COPY,
        atMillis = 1_000L * number,
        entries = listOf(LoggedEntry(name = "file-" + number)),
    )

    @Before
    fun setUp() {
        context.getSharedPreferences("catfe_history", Context.MODE_PRIVATE).edit().clear().commit()
        store = OperationHistoryStore(context)
    }

    @Test
    fun `it keeps fifty by default`() {
        assertEquals(OperationLogRules.MAX_ENTRIES, store.keep())
        assertTrue(store.recording())
    }

    @Test
    fun `a short list keeps only the newest`() {
        store.saveKeep(50)
        (1..60).forEach { store.record(operation(it)) }
        val kept = store.all()
        assertEquals(50, kept.size)
        assertEquals("op-60", kept.first().id)
    }

    @Test
    fun `shortening the list drops the oldest at once`() {
        store.saveKeep(250)
        (1..120).forEach { store.record(operation(it)) }
        assertEquals(120, store.all().size)
        store.saveKeep(100)
        assertEquals(100, store.all().size)
        assertEquals("op-120", store.all().first().id)
    }

    @Test
    fun `turning recording off keeps what is already there`() {
        store.record(operation(1))
        store.record(operation(2))
        store.saveRecording(false)
        store.record(operation(3))
        assertEquals(listOf("op-2", "op-1"), store.all().map { it.id })
    }

    @Test
    fun `a size that is not one of the choices falls back to fifty`() {
        store.saveKeep(7)
        assertEquals(OperationLogRules.MAX_ENTRIES, store.keep())
    }
}
