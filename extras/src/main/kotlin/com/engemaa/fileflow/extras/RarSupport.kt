package com.engemaa.fileflow.extras

import com.engemaa.fileflow.core.archive.ZipEntryInfo
import com.engemaa.fileflow.core.archive.ZipExtractReport
import com.engemaa.fileflow.core.archive.ZipSink
import java.io.InputStream

/**
 * The one door the app reaches RAR through.
 *
 * The app cannot refer to this folder directly - the simple edition is this repository with
 * `extras/` deleted - so it looks this class up by name and calls these methods. Every parameter
 * and every answer is a type from the core, which both sides have, so the call survives being
 * made without an import.
 */
object RarSupport {

    /** What is inside a RAR, listed without taking anything out. */
    @JvmStatic
    fun list(input: InputStream, password: String?): List<ZipEntryInfo> =
        RarArchive().list(input, password)

    /** Takes a RAR apart into [sink], under the same rules as every other format. */
    @JvmStatic
    fun extract(
        input: InputStream,
        sink: ZipSink,
        selection: Set<String>?,
        password: String?,
        onProgress: (String) -> Unit,
    ): ZipExtractReport = RarArchive().extract(input, sink, selection, password, onProgress)
}
