package com.engemaa.fileflow.core.archive

import java.io.OutputStream

/**
 * A sink that writes an entry under the name the plan chose for it, or not at all.
 *
 * The extraction rules already work out what happens to every entry before anything is
 * written - replace, skip, or rename - but the readers write by the entry's own path. This is
 * the small piece in between: it takes the plan and hands every write to the real sink under
 * the name the plan decided, so the four answers he chose on the screen actually reach the
 * disk without the readers knowing anything about them.
 */
class PlannedZipSink(
    private val inner: ZipSink,
    private val plan: ExtractionPlan,
) : ZipSink {

    /** What was left out because the plan skipped it. */
    val skipped: MutableList<String> = mutableListOf()

    override fun createDirectory(path: String) {
        val target = plan.writes[path] ?: return
        inner.createDirectory(target)
    }

    override fun openEntry(path: String): OutputStream {
        val target = plan.writes[path]
        if (target == null) {
            skipped += path
            // A skipped entry still has to give the reader somewhere to put its bytes; the
            // stream goes nowhere, and nothing is created. Written out by hand rather than
            // through OutputStream.nullOutputStream(), which is a Java 11 method and not on
            // the Android versions this app still runs on.
            return Discard
        }
        return inner.openEntry(target)
    }

    override fun commitEntry(path: String) {
        plan.writes[path]?.let { inner.commitEntry(it) }
    }

    override fun discardEntry(path: String) {
        plan.writes[path]?.let { inner.discardEntry(it) }
    }
}

/** A stream that throws away what is written to it. */
private object Discard : OutputStream() {
    override fun write(byte: Int) = Unit

    override fun write(buffer: ByteArray, offset: Int, length: Int) = Unit
}
