package com.engemaa.fileflow.core.archive

/**
 * Finding the parts of a split archive that is being read back.
 *
 * A split archive is only an archive when every part is beside it. [SplitVolumes] names the
 * parts when they are written; this reads those names back: which parts make up the archive a
 * tapped file belongs to, in order, and which of them are not there.
 *
 * The two shapes are the two the writer produces, and they are different on purpose:
 *
 * - A split ZIP is `photos.z01`, `photos.z02`, `photos.zip` - the format's own volume naming,
 *   which is what WinRAR and 7-Zip open. The `.zip` is the LAST part, so a tapped `.zip` that
 *   has `.z01` beside it is the end of a set rather than a whole archive.
 * - A split 7z or tar is `photos.7z.001`, `photos.7z.002` - plain byte ranges, so the parts
 *   add up in number order and the first one carries the archive's own header.
 */
object SplitReading {

    /** One split archive, as the folder it lives in shows it. */
    data class Split(
        /** The archive's name without any part ending, such as `photos`. */
        val baseName: String,
        /** The format the parts add up to. */
        val type: ArchiveType,
        /** Every part, in the order they must be read. */
        val parts: List<String>,
        /** The parts that are not in the folder, in order. */
        val missing: List<String>,
    ) {
        /** True when every part is there, so the archive can be read. */
        val complete: Boolean get() = missing.isEmpty()
    }

    private val ZIP_VOLUME = Regex("""^(.*)\.z(\d{2,})$""", RegexOption.IGNORE_CASE)
    private val BYTE_RANGE = Regex("""^(.*)\.(7z|tar)\.(\d{3,})$""", RegexOption.IGNORE_CASE)

    /**
     * The split archive [name] is part of, or null when it is not part of one.
     *
     * [inFolder] is every name in the folder it was found in, which is what decides whether a
     * `.zip` is the last part of a set and whether the set is whole.
     */
    fun partsOf(name: String, inFolder: Set<String>): Split? {
        val lower = inFolder.map { it.lowercase() }
        val present: (String) -> Boolean = { candidate -> lower.contains(candidate.lowercase()) }

        ZIP_VOLUME.matchEntire(name)?.let { match ->
            val base = match.groupValues[1]
            return zipSet(base, inFolder, present)
        }
        BYTE_RANGE.matchEntire(name)?.let { match ->
            val base = match.groupValues[1]
            val type = if (match.groupValues[2].equals("tar", true)) ArchiveType.TAR else ArchiveType.SEVEN_Z
            return byteRangeSet(base, type, inFolder)
        }
        // A .zip that has .z01 beside it is the last volume of a set, not a whole archive.
        if (name.endsWith(".zip", ignoreCase = true)) {
            val base = name.substringBeforeLast('.')
            if (present(base + ".z01")) return zipSet(base, inFolder, present)
        }
        return null
    }

    private fun zipSet(base: String, inFolder: Set<String>, present: (String) -> Boolean): Split {
        // The volumes run from .z01 up to the highest one there, and the .zip ends the set.
        var highest = 0
        inFolder.forEach { candidate ->
            ZIP_VOLUME.matchEntire(candidate)?.let { match ->
                if (match.groupValues[1].equals(base, ignoreCase = true)) {
                    highest = maxOf(highest, match.groupValues[2].toIntOrNull() ?: 0)
                }
            }
        }
        val names = mutableListOf<String>()
        for (number in 1..highest) {
            val padded = if (number < 10) "0$number" else "$number"
            names += "$base.z$padded"
        }
        names += "$base.zip"
        val missing = names.filterNot { present(it) }
        return Split(baseName = base, type = ArchiveType.ZIP, parts = names, missing = missing)
    }

    private fun byteRangeSet(base: String, type: ArchiveType, inFolder: Set<String>): Split {
        val ending = if (type == ArchiveType.TAR) "tar" else "7z"
        var highest = 0
        inFolder.forEach { candidate ->
            BYTE_RANGE.matchEntire(candidate)?.let { match ->
                if (match.groupValues[1].equals(base, ignoreCase = true) &&
                    match.groupValues[2].equals(ending, ignoreCase = true)
                ) {
                    highest = maxOf(highest, match.groupValues[3].toIntOrNull() ?: 0)
                }
            }
        }
        val names = (1..maxOf(highest, 1)).map { number ->
            val padded = when {
                number < 10 -> "00$number"
                number < 100 -> "0$number"
                else -> "$number"
            }
            "$base.$ending.$padded"
        }
        val missing = names.filterNot { candidate ->
            inFolder.any { it.equals(candidate, ignoreCase = true) }
        }
        return Split(baseName = base, type = type, parts = names, missing = missing)
    }
}
