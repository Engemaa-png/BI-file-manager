package com.engemaa.fileflow.core.model

/**
 * The shape of the letters in the app.
 *
 * These are families Android already has, so choosing one costs nothing to
 * download and works with no network at all.
 */
enum class AppTypeface {
    DEFAULT,
    SANS,
    SERIF,
    MONO,
    ;

    companion object {
        fun fromName(name: String?): AppTypeface =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DEFAULT
    }
}
