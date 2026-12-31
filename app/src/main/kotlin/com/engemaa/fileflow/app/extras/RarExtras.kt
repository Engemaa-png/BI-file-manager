package com.engemaa.fileflow.app.extras

import com.engemaa.fileflow.core.archive.ZipEntryInfo
import com.engemaa.fileflow.core.archive.ZipExtractReport
import com.engemaa.fileflow.core.archive.ZipSink
import com.engemaa.fileflow.feature.browser.ports.RarBridge
import java.io.InputStream
import kotlin.jvm.functions.Function1

/**
 * The app's door to the RAR reader in the extras folder.
 *
 * Same reason as [Extras]: the simple edition is this repository with `extras/` deleted, so the
 * class is looked up by name and its absence is the simple edition rather than an error. Nothing
 * is imported from that folder, which is what keeps deleting it a complete way to build without
 * it - and with it, without the licence it carries.
 */
object RarExtras {

    private const val CLASS_NAME = "com.engemaa.fileflow.extras.RarSupport"

    /** The reader, or null when this build has no extras. */
    fun bridge(): RarBridge? = runCatching {
        val type = Class.forName(CLASS_NAME)
        val list = type.getMethod("list", InputStream::class.java, String::class.java)
        val extract = type.getMethod(
            "extract",
            InputStream::class.java,
            ZipSink::class.java,
            Set::class.java,
            String::class.java,
            Function1::class.java,
        )
        object : RarBridge {
            override fun list(input: InputStream, password: String?): List<ZipEntryInfo> {
                @Suppress("UNCHECKED_CAST")
                return list.invoke(null, input, password) as List<ZipEntryInfo>
            }

            override fun extract(
                input: InputStream,
                sink: ZipSink,
                selection: Set<String>?,
                password: String?,
                onProgress: (String) -> Unit,
            ): ZipExtractReport {
                @Suppress("UNCHECKED_CAST")
                return extract.invoke(null, input, sink, selection, password, onProgress)
                    as ZipExtractReport
            }
        }
    }.getOrNull()
}
