package com.engemaa.fileflow.core.model

/**
 * The work an interrupted operation was doing, kept so the rest of it can be run.
 *
 * Only work that can be repeated safely carries one of these. A delete does not: the items
 * are gone, and running it again would not put anything back. A copy or a move does, because
 * running it again over the same destination finishes what stopped, and anything that already
 * landed is skipped rather than copied twice.
 *
 * It is stored as one line of text in the journal, so the notice can still offer to finish the
 * job after the app has been closed and reopened.
 */
data class RepeatRequest(
    val kind: RepeatKind,
    val destinationFolderId: String,
    val destinationName: String,
    val files: List<StorageFile>,
) {

    /** One line of text, lossless, for the journal to keep. */
    fun encode(): String {
        val out = StringBuilder()
        out.append(kind.name).append(SEP_FIELD)
        out.append(field(destinationFolderId)).append(SEP_FIELD)
        out.append(field(destinationName))
        files.forEach { file ->
            out.append(SEP_RECORD)
            out.append(field(file.id)).append(SEP_FIELD)
            out.append(field(file.name)).append(SEP_FIELD)
            out.append(field(file.parentId)).append(SEP_FIELD)
            out.append(field(if (file.isDirectory) "1" else "0")).append(SEP_FIELD)
            out.append(field(file.size?.toString())).append(SEP_FIELD)
            out.append(field(file.modifiedAt?.toString())).append(SEP_FIELD)
            out.append(field(file.mimeType)).append(SEP_FIELD)
            out.append(field(file.providerId))
        }
        return out.toString()
    }

    companion object {
        /** Separators that cannot appear in a file name, so the line stays unambiguous. */
        private const val SEP_FIELD = '\u001f'
        private const val SEP_RECORD = '\u001e'

        /** A value that is not there. Distinct from an empty string. */
        private const val NOTHING = "\u0000"

        private fun field(value: String?): String =
            (value ?: NOTHING).replace(SEP_FIELD, ' ').replace(SEP_RECORD, ' ')

        private fun unfield(value: String): String? = if (value == NOTHING) null else value

        /**
         * Reads back what [encode] wrote, or null when the line is not one this version
         * understands. A journal that cannot be read is not a reason to crash the app.
         */
        fun decode(text: String?): RepeatRequest? {
            if (text.isNullOrBlank()) return null
            val records = text.split(SEP_RECORD)
            val head = records.firstOrNull()?.split(SEP_FIELD) ?: return null
            if (head.size < 3) return null
            val kind = RepeatKind.entries.firstOrNull { it.name == head[0] } ?: return null
            val files = records.drop(1).mapNotNull { record ->
                val parts = record.split(SEP_FIELD)
                if (parts.size < 8) return@mapNotNull null
                StorageFile(
                    id = parts[0],
                    name = parts[1],
                    parentId = unfield(parts[2]),
                    isDirectory = parts[3] == "1",
                    size = parts[4].toLongOrNull(),
                    modifiedAt = parts[5].toLongOrNull(),
                    mimeType = unfield(parts[6]),
                    providerId = parts[7],
                )
            }
            if (files.isEmpty()) return null
            return RepeatRequest(
                kind = kind,
                destinationFolderId = head[1],
                destinationName = unfield(head[2]).orEmpty(),
                files = files,
            )
        }
    }
}

/** The kinds of work that can be run again from what the journal kept. */
enum class RepeatKind {
    COPY,
    MOVE,
}
