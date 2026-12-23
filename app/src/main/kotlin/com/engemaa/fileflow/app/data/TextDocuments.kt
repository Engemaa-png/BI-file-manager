package com.engemaa.fileflow.app.data

import android.content.Context
import android.net.Uri
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.app.screens.TextDocument
import com.engemaa.fileflow.core.model.TextBytes
import com.engemaa.fileflow.app.screens.TextFiles
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.charset.CodingErrorAction

/**
 * The two places a text file can come from, read and written the same way.
 *
 * A file inside the storage Catfe browses is read and written through its provider; a file
 * another app handed over is read and written through the permission Android granted for
 * that one document. Both end up as a [TextDocument], which is all the editor needs.
 */
object TextDocuments {

    /**
     * Whether a file in the list should open in the editor.
     *
     * The ending is no longer the answer, in either direction: a .py or a .cpp is text and
     * opens, and a file called .txt whose bytes are a picture does not. What decides is the
     * first few kilobytes. A file that cannot be read at all falls back to what its name and
     * type say, because a file that will not open is not evidence about its contents.
     */
    suspend fun opensAsText(provider: StorageProvider, file: StorageFile): Boolean {
        val head = withContext(Dispatchers.IO) {
            runCatching { provider.openRead(file.id).use { it.readAtMost(SNIFF_BYTES) } }.getOrNull()
        } ?: return TextFiles.wants(file.name, file.mimeType)
        return TextBytes.looksLikeText(head)
    }

    /** How much of a file is enough to say whether it is text. */
    private const val SNIFF_BYTES = 8 * 1024

    /** A file the browser found, opened through the provider that owns it. */
    suspend fun fromStorage(provider: StorageProvider, file: StorageFile): TextDocument {
        val (text, tooBig, unreadable, notText) =
            withContext(Dispatchers.IO) { read(provider, file) }
        val canWrite = withContext(Dispatchers.IO) {
            runCatching { provider.capabilities(file.id).canWrite }.getOrDefault(false)
        }
        return TextDocument(
            name = file.name,
            text = text,
            readOnly = tooBig || unreadable || !canWrite || notText,
            problem = when {
                tooBig -> R.string.text_editor_too_big
                unreadable -> R.string.text_editor_cannot_read
                // A file that is not text is shown saying so rather than as a page of
                // nonsense he could type over and save.
                notText -> R.string.text_editor_not_text
                else -> null
            },
            write = { newText ->
                withContext(Dispatchers.IO) {
                    provider.openWrite(
                        parentId = requireNotNull(file.parentId) {
                            "a file with no folder cannot be written back"
                        },
                        name = file.name,
                        mimeType = file.mimeType ?: TextFiles.mimeFor(file.name),
                    ).use { out -> out.write(newText.toByteArray(Charsets.UTF_8)) }
                }
            },
        )
    }

    /** A file handed over by another app, opened through the permission for it. */
    fun fromUri(context: Context, uri: Uri, name: String, canWrite: Boolean): TextDocument {
        var body = ""
        var problem: Int? = null
        val resolver = context.contentResolver
        val bytes = runCatching {
            resolver.openInputStream(uri)?.use { it.readAtMost(TextFiles.MAX_BYTES + 1) }
        }.getOrNull()
        when {
            bytes == null -> problem = R.string.text_editor_cannot_read
            bytes.size > TextFiles.MAX_BYTES -> problem = R.string.text_editor_too_big
            // The same answer as in the list: what is inside decides, not what it is called.
            !TextBytes.looksLikeText(bytes) -> problem = R.string.text_editor_not_text
            else -> body = decode(bytes)
        }
        val readOnly = problem != null || !canWrite
        return TextDocument(
            name = name,
            text = body,
            readOnly = readOnly,
            problem = problem,
            writeProblem = R.string.text_editor_cannot_write_shared,
            write = { newText ->
                withContext(Dispatchers.IO) {
                    val out = resolver.openOutputStream(uri, "wt")
                        ?: throw IllegalStateException("no write access")
                    out.use { it.write(newText.toByteArray(Charsets.UTF_8)) }
                }
            },
        )
    }

    /**
     * A document another app handed over that could not be opened at all.
     *
     * The page used to wait for a document that never arrived and spin for ever, which reads
     * as the app ignoring him. Now it opens and says it cannot read the file, with the way
     * back where it always is.
     */
    fun unreadable(context: Context, uri: Uri): TextDocument = TextDocument(
        name = displayName(context, uri),
        text = "",
        readOnly = true,
        problem = R.string.text_editor_cannot_read,
        writeProblem = R.string.text_editor_cannot_write_shared,
        write = { throw IllegalStateException("this document was never read") },
    )

    /** What the file is called where it came from, which is what the page shows. */
    fun displayName(context: Context, uri: Uri): String {
        val fromProvider = runCatching {
            context.contentResolver
                .query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull()
        return fromProvider ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Text"
    }

    private suspend fun read(
        provider: StorageProvider,
        file: StorageFile,
    ): Read = try {
        val bytes = provider.openRead(file.id).use { it.readAtMost(TextFiles.MAX_BYTES + 1) }
        when {
            bytes.size > TextFiles.MAX_BYTES -> Read("", tooBig = true, unreadable = false)
            !TextBytes.looksLikeText(bytes) -> Read("", tooBig = false, unreadable = false, notText = true)
            else -> Read(decode(bytes), tooBig = false, unreadable = false)
        }
    } catch (error: Exception) {
        Read("", tooBig = false, unreadable = true)
    }

    /** What reading a file answered: its text, and the three reasons it may have none. */
    private data class Read(
        val text: String,
        val tooBig: Boolean,
        val unreadable: Boolean,
        val notText: Boolean = false,
    )

    /**
     * The bytes as text.
     *
     * A file that is not valid UTF-8 is still shown, with the bad bytes replaced rather than
     * refused: a note with one odd character in it is still a note he can read and fix. A
     * byte-order mark is dropped, because it would otherwise sit invisibly in front of the
     * first line and be written back on every save.
     */
    fun decode(bytes: ByteArray): String {
        val start = if (
            bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            3
        } else {
            0
        }
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE)
        return runCatching {
            decoder.decode(java.nio.ByteBuffer.wrap(bytes, start, bytes.size - start)).toString()
        }.getOrDefault(String(bytes, start, bytes.size - start, Charsets.ISO_8859_1))
    }
}

/** Reads at most [limit] bytes, so a huge file cannot be pulled into memory to find out. */
internal fun java.io.InputStream.readAtMost(limit: Int): ByteArray {
    val buffer = java.io.ByteArrayOutputStream()
    val chunk = ByteArray(16 * 1024)
    var total = 0
    while (total < limit) {
        val read = read(chunk, 0, minOf(chunk.size, limit - total))
        if (read <= 0) break
        buffer.write(chunk, 0, read)
        total += read
    }
    return buffer.toByteArray()
}

/**
 * Changing a word everywhere in a file.
 *
 * He asked for the thing that changes one word and changes it everywhere in the file, and
 * it was missing. The rules are plain and live here so they can be tested without a screen:
 * the search is literal (no patterns, so a full stop or a bracket is just itself), it is
 * case-sensitive unless he says otherwise, and an empty search changes nothing rather than
 * putting the replacement between every letter.
 */
object TextReplace {

    /** How many times [find] appears in [text], counted the way the replacement counts. */
    fun count(text: String, find: String, matchCase: Boolean = true): Int {
        if (find.isEmpty()) return 0
        val haystack = if (matchCase) text else text.lowercase()
        val needle = if (matchCase) find else find.lowercase()
        var found = 0
        var at = haystack.indexOf(needle)
        while (at >= 0) {
            found++
            at = haystack.indexOf(needle, at + needle.length)
        }
        return found
    }

    /** [text] with every appearance of [find] replaced. Nothing changes when [find] is empty. */
    fun all(text: String, find: String, replacement: String, matchCase: Boolean = true): String {
        if (find.isEmpty()) return text
        if (matchCase) return text.replace(find, replacement)
        // Replacing without regard to case has to keep what it did not touch, so the walk is
        // done by hand: a case-insensitive replace of the whole string would need a pattern,
        // and a pattern would read his full stop as "any character".
        val out = StringBuilder()
        var from = 0
        val haystack = text.lowercase()
        val needle = find.lowercase()
        var at = haystack.indexOf(needle)
        while (at >= 0) {
            out.append(text, from, at)
            out.append(replacement)
            from = at + needle.length
            at = haystack.indexOf(needle, from)
        }
        out.append(text, from, text.length)
        return out.toString()
    }
}
