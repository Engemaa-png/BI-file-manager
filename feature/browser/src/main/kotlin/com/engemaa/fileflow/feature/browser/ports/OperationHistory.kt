package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.model.LoggedOperation

/**
 * Where the record of finished operations lives. The browser writes to it as
 * operations complete and reads it back for the history sheet.
 */
interface OperationHistoryRepository {
    fun all(): List<LoggedOperation>

    fun record(operation: LoggedOperation)

    fun remove(id: String)
}
