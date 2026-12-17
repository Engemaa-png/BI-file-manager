package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.app.automation.whenItWas
import com.engemaa.fileflow.app.read

/** What one folder looked like when it was last read, and when that was. */
data class CachedListing(val files: List<StorageFile>, val readAt: Long)

/**
 * The last reading of a folder, kept so it can be shown while a fresh one is read.
 *
 * A server can take seconds to answer, and showing nothing for those seconds is
 * worse than showing what was there a minute ago, as long as the screen says that
 * is what it is doing. Nothing here decides what is old: the browser asks for a
 * snapshot and labels it with the time it was read.
 */
interface ListingCache {
    fun read(providerId: String, folderId: String): CachedListing?
    fun write(providerId: String, folderId: String, files: List<StorageFile>)
    fun forget(providerId: String, folderId: String)
}

/** How a snapshot is described on screen, in words rather than a timestamp. */
object ListingAge {

    /**
     * How long ago something was read, as a number and a unit.
     *
     * It is data rather than a sentence: the words are made where the line is drawn, in the
     * language the app is speaking, so an Arabic screen does not get "a moment ago" in the
     * middle of it. [describe] turns it into that sentence.
     */
    data class Age(val amount: Long, val unit: Unit) {
        /** What the number counts. */
        enum class Unit {
            /** Less than a minute. */
            MOMENT,

            /** One minute, said as a word rather than as a number. */
            ONE_MINUTE,

            /** A number of minutes. */
            MINUTES,

            /** One hour. */
            ONE_HOUR,

            /** A number of hours. */
            HOURS,

            /** A number of days. */
            DAYS,
        }
    }

    fun of(readAt: Long, now: Long): Age {
        val seconds = ((now - readAt) / 1000L).coerceAtLeast(0L)
        return when {
            seconds < 45 -> Age(0L, Age.Unit.MOMENT)
            seconds < 90 -> Age(1L, Age.Unit.ONE_MINUTE)
            seconds < 3600 -> Age(seconds / 60L, Age.Unit.MINUTES)
            seconds < 7200 -> Age(1L, Age.Unit.ONE_HOUR)
            seconds < 86_400 -> Age(seconds / 3600L, Age.Unit.HOURS)
            else -> Age(seconds / 86_400L, Age.Unit.DAYS)
        }
    }

    /**
     * The age of a listing, in the language the app is speaking.
     *
     * It is on the object rather than an extension so the app module, which shows the same line
     * for a saved server, calls it by its own name.
     */
    fun words(context: android.content.Context, age: Age): String = when (age.unit) {
        Age.Unit.MOMENT -> context.getString(R.string.age_moment)
        Age.Unit.ONE_MINUTE -> context.getString(R.string.age_one_minute)
        Age.Unit.MINUTES -> context.resources.getQuantityString(
            R.plurals.age_minutes,
            age.amount.toInt(),
            age.amount.toInt(),
        )

        Age.Unit.ONE_HOUR -> context.getString(R.string.age_one_hour)
        Age.Unit.HOURS -> context.resources.getQuantityString(
            R.plurals.age_hours,
            age.amount.toInt(),
            age.amount.toInt(),
        )

        Age.Unit.DAYS -> context.resources.getQuantityString(
            R.plurals.age_days,
            age.amount.toInt(),
            age.amount.toInt(),
        )
    }

    /** The line above the list, saying what is on screen and what is happening. */
    fun notice(
        context: android.content.Context,
        readAt: Long,
        now: Long,
        reading: Boolean,
        failed: Boolean,
    ): String {
        val whenItWas = context.getString(R.string.notice_read, words(context, of(readAt, now)))
        return when {
            failed -> context.getString(R.string.notice_failed, whenItWas)
            reading -> context.getString(R.string.notice_reading, whenItWas)
            else -> context.getString(R.string.notice_showing, whenItWas)
        }
    }
}

