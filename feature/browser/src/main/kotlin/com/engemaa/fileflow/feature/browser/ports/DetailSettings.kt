package com.engemaa.fileflow.feature.browser.ports

import androidx.annotation.StringRes
import com.engemaa.fileflow.feature.browser.R

/**
 * The small details under a file name, and which of them he wants to see.
 *
 * A row can say the size, the date and the kind of thing; on a phone-sized screen
 * all three at once is a lot of small text, so the list is his to thin out. Nothing
 * here is about the file itself, only about what the list prints.
 */
enum class DetailField {
    SIZE,
    DATE,
    TYPE,
    ;

    /**
     * The word for this field, as a resource id.
     *
     * A field says its own name in the language the app is speaking, so the word cannot be
     * English on the enum: the screen asks for it and resolves it.
     */
    @get:StringRes
    val label: Int
        get() = when (this) {
            SIZE -> R.string.detail_size
            DATE -> R.string.detail_date
            TYPE -> R.string.detail_type
        }
}

data class DetailSettings(val fields: Set<DetailField> = setOf(DetailField.SIZE, DetailField.DATE)) {

    fun shows(field: DetailField): Boolean = field in fields

    /** A change that can never leave the row with nothing to say. */
    fun with(field: DetailField, on: Boolean): DetailSettings {
        val next = if (on) fields + field else fields - field
        return if (next.isEmpty()) this else DetailSettings(next)
    }
}

/** Where the choice lives. The app supplies a store; the browser only reads it. */
interface DetailSettingsRepository {
    fun read(): DetailSettings

    fun write(settings: DetailSettings)
}
