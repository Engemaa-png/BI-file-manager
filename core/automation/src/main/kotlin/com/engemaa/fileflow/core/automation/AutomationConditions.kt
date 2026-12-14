package com.engemaa.fileflow.core.automation

import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** A condition is a field, a comparison and a value. */
sealed interface Condition {

    /** The file's name, with its extension. */
    data class Name(
        val comparison: TextComparison,
        val text: String,
    ) : Condition

    /** The extension alone, without the dot. */
    data class Extension(
        val comparison: TextComparison,
        val text: String,
    ) : Condition

    /** The folder the file sits in, which is what a path condition means here. */
    data class FolderPath(
        val comparison: TextComparison,
        val text: String,
    ) : Condition

    data class Size(
        val comparison: NumberComparison,
        val bytes: Long,
    ) : Condition

    /** A date condition: older or newer than an amount of days or months. */
    data class Modified(
        val comparison: TimeComparison,
        val amount: Int,
        val unit: AgeUnit,
    ) : Condition

    /**
     * Where the file is: in the bin, or deleted for good.
     *
     * He asked for both, so both are here and both can be selected. Only the bin
     * one can drive an action, and [canDriveAction] says so in code rather than
     * leaving the screen to remember it: a file deleted for good no longer
     * exists, so nothing can be done to it afterwards. The permanent case is
     * kept as a record of what he asked for, never as a claim that it does
     * something.
     */
    /** The file's contents, by SHA-256, compared with a value he was given. */
    data class Hash(val value: String) : Condition

    data class Deletion(
        val kind: DeletionKind,
        /** How long it has been there, when he wants to narrow it down. */
        val olderThan: Int? = null,
        val unit: AgeUnit = AgeUnit.DAYS,
    ) : Condition
}

enum class DeletionKind {
    IN_BIN,
    PERMANENT,
}

/** False for the one condition that cannot act on anything. */
val Condition.canDriveAction: Boolean
    get() = !(this is Condition.Deletion && kind == DeletionKind.PERMANENT)

/** Whether working this condition out means reading the whole file. */
val Condition.needsContents: Boolean
    get() = this is Condition.Hash

enum class TextComparison {
    IS,
    IS_NOT,
    CONTAINS,
    DOES_NOT_CONTAIN,
    STARTS_WITH,
    ENDS_WITH,

    /**
     * A regular expression, for the names a plain comparison cannot describe:
     * screenshots that end in a timestamp, invoices numbered by year.
     *
     * A pattern that does not compile matches nothing rather than throwing inside a
     * run, and the builder refuses to save one: an expression that quietly matched
     * nothing would look like a rule that works.
     */
    MATCHES,
}

enum class NumberComparison {
    GREATER,
    LESS,
    EQUALS,
}

enum class TimeComparison {
    OLDER_THAN,
    NEWER_THAN,
}

enum class AgeUnit {
    DAYS,
    MONTHS,
}

/**
 * Whether one condition holds for one file.
 *
 * A file with no date never satisfies a date condition: "older than three days"
 * cannot be true of something whose age nobody knows, and quietly treating it as
 * true would let a rule act on a file it was never told about.
 */
internal fun Condition.holdsFor(file: AutomationFile, now: Instant): Boolean = when (this) {
    is Condition.Name -> textMatches(file.name, comparison, text)
    is Condition.Extension -> textMatches(file.extensionOf(), comparison, text)
    is Condition.FolderPath -> textMatches(file.folderPath, comparison, text)
    is Condition.Size -> when (comparison) {
        NumberComparison.GREATER -> file.size > bytes
        NumberComparison.LESS -> file.size < bytes
        NumberComparison.EQUALS -> file.size == bytes
    }
    is Condition.Hash -> {
        val wanted = value.trim().lowercase()
        val held = file.contentHash?.lowercase()
        wanted.isNotEmpty() && held != null && held == wanted
    }
    is Condition.Deletion -> when (kind) {
        DeletionKind.PERMANENT -> false
        DeletionKind.IN_BIN -> {
            if (!file.inBin) {
                false
            } else if (olderThan == null || olderThan < 0) {
                true
            } else {
                val since = file.inBinSince
                since != null && since < cutoffBefore(now, olderThan, unit).toEpochMilli()
            }
        }
    }
    is Condition.Modified -> {
        val modified = file.modifiedAt
        if (modified == null || amount < 0) {
            false
        } else {
            val cutoff = cutoffBefore(now, amount, unit).toEpochMilli()
            when (comparison) {
                TimeComparison.OLDER_THAN -> modified < cutoff
                TimeComparison.NEWER_THAN -> modified >= cutoff
            }
        }
    }
}

/** The instant an age condition counts back to. Months are calendar months. */
private fun cutoffBefore(now: Instant, amount: Int, unit: AgeUnit): Instant {
    val zoned = ZonedDateTime.ofInstant(now, ZoneOffset.UTC)
    return when (unit) {
        AgeUnit.DAYS -> zoned.minusDays(amount.toLong()).toInstant()
        AgeUnit.MONTHS -> zoned.minusMonths(amount.toLong()).toInstant()
    }
}

private fun textMatches(value: String, comparison: TextComparison, expected: String): Boolean {
    val left = value.lowercase()
    val right = expected.trim().lowercase()
    return when (comparison) {
        TextComparison.IS -> left == right
        TextComparison.IS_NOT -> left != right
        TextComparison.CONTAINS -> left.contains(right)
        TextComparison.DOES_NOT_CONTAIN -> !left.contains(right)
        TextComparison.STARTS_WITH -> left.startsWith(right)
        TextComparison.ENDS_WITH -> left.endsWith(right)
        TextComparison.MATCHES -> runCatching {
            Regex(expected, RegexOption.IGNORE_CASE).containsMatchIn(value)
        }.getOrDefault(false)
    }
}

/** The extension of a name, without the dot, or empty. */
private fun AutomationFile.extensionOf(): String {
    if (isDirectory) return ""
    val dot = name.lastIndexOf('.')
    return if (dot <= 0 || dot == name.length - 1) "" else name.substring(dot + 1)
}
