package com.engemaa.fileflow.feature.browser

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Date wording in one place, so every row and tile shows the same thing. */
internal object ItemFormatting {

    private val format = SimpleDateFormat("d MMM yyyy", Locale.getDefault())

    fun date(millis: Long): String = format.format(Date(millis))
}
