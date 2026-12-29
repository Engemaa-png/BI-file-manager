package com.engemaa.fileflow.core.archive

/**
 * The naming and sizing of a split archive, before anything is written.
 *
 * He asked for the split so a big archive can be sent in parts, and for both formats rather
 * than 7z only. The two formats do not split the same way, and the difference matters when he
 * hands the parts to somebody:
 *
 * - A split ZIP is one archive cut into numbered volumes with the last one carrying the .zip
 *   ending: `photos.z01`, `photos.z02`, `photos.zip`. That is what WinRAR and 7-Zip both open,
 *   because it is the shape the ZIP format itself describes.
 * - A split 7z is the archive cut into plain byte ranges: `photos.7z.001`, `photos.7z.002`.
 *   7-Zip and this app read those; WinRAR does not read 7z volumes at all, which the screen
 *   says so nobody sends one to somebody on WinRAR and waits for it to fail.
 */
object SplitVolumes {

    /**
     * The size of each part for [total] bytes cut at [part] bytes, or one part of everything.
     *
     * The last part is whatever is left over, which is why a split archive's final volume is
     * usually smaller than the others.
     */
    fun sizes(total: Long, part: Long?): List<Long> {
        if (part == null || part <= 0 || total <= part) return listOf(total)
        val sizes = mutableListOf<Long>()
        var left = total
        while (left > part) {
            sizes += part
            left -= part
        }
        if (left > 0) sizes += left
        return sizes
    }

    /** How many parts [total] bytes make at [part] bytes each. */
    fun count(total: Long, part: Long?): Int = sizes(total, part).size

    /**
     * The name of part [index] of [count] for an archive called [baseName].
     *
     * [baseName] is the archive's own name without an ending, so `photos` gives `photos.z01`
     * and `photos.zip`; a name that already carries the ending is accepted too, because the
     * screen hands over whatever he typed.
     */
    fun nameFor(baseName: String, type: ArchiveType, index: Int, count: Int): String {
        val base = baseName.substringBeforeLast('.', baseName).ifBlank { baseName }
        val last = index == count - 1
        return when (type) {
            ArchiveType.ZIP -> if (last) {
                "$base.zip"
            } else {
                // The ZIP format numbers its volumes from 1 and pads to two digits up to 9,
                // which is the shape the format itself describes.
                val number = index + 1
                base + ".z" + if (number < 10) "0$number" else "$number"
            }
            ArchiveType.SEVEN_Z -> {
                val number = index + 1
                val padded = if (number < 10) "00$number" else if (number < 100) "0$number" else "$number"
                "$base.7z.$padded"
            }
            // tar has no volumes of its own either, so its parts are plain byte ranges the
            // same way 7z's are, and the ending says which format they add up to.
            ArchiveType.TAR -> {
                val number = index + 1
                val padded = if (number < 10) "00$number" else if (number < 100) "0$number" else "$number"
                "$base.tar.$padded"
            }
        }
    }

    /** Every part name a split archive of [count] parts needs. */
    fun namesFor(baseName: String, type: ArchiveType, count: Int): List<String> =
        (0 until count).map { nameFor(baseName, type, it, count) }

    /**
     * The parts that are not there.
     *
     * A split archive with one part missing is not a smaller archive, it is a broken one: the
     * reader either fails or, worse, hands over something that looks complete. This is what
     * lets the app say which part is missing instead of that the archive is damaged.
     */
    fun missing(expected: List<String>, present: Set<String>): List<String> =
        expected.filterNot { name -> present.any { it.equals(name, ignoreCase = true) } }
}
