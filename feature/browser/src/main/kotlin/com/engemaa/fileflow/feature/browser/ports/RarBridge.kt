package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.archive.ZipEntryInfo
import com.engemaa.fileflow.core.archive.ZipExtractReport
import com.engemaa.fileflow.core.archive.ZipSink
import java.io.InputStream

/**
 * Opening RAR archives, when this build can.
 *
 * RAR is the one format the app does not read by itself: its reader is under a licence the
 * simple edition does not carry, so it lives in the extras folder and the app reaches it through
 * this door. Null means this build has no extras, which is not a failure - the app says RAR is
 * part of the full edition rather than pretending the file is damaged.
 */
interface RarBridge {

    /** What is inside, listed without taking anything out. */
    fun list(input: InputStream, password: String?): List<ZipEntryInfo>

    /** Takes the archive apart into [sink], under the same rules as every other format. */
    fun extract(
        input: InputStream,
        sink: ZipSink,
        selection: Set<String>?,
        password: String?,
        onProgress: (String) -> Unit,
    ): ZipExtractReport
}
