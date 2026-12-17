package com.engemaa.fileflow.feature.browser

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.engemaa.fileflow.app.locale

/** Date wording in one place, so every row and tile shows the same thing. */
internal object ItemFormatting {

    /**
     * A day, written in the language the app is speaking.
     *
     * The locale comes from the caller rather than from the phone: a screen in Arabic that
     * named the month in English would be half translated, and the pieces of the line would
     * be reordered around the English word by the text direction.
     */
    fun date(millis: Long, locale: Locale = Locale.getDefault()): String =
        SimpleDateFormat("d MMM yyyy", locale).format(Date(millis))
}
