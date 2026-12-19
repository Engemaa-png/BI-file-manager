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

/**
 * How heavy the letters are drawn.
 *
 * The weight is applied to every style the theme hands out, so one choice makes the whole
 * app lighter or heavier without a screen having to opt in. It is a small set on purpose: a
 * slider over every weight Android has would mostly produce pairs that look the same, and a
 * thin weight at a small size stops being readable.
 */
enum class AppTextWeight {
    LIGHT,
    NORMAL,
    MEDIUM,
    BOLD,
    ;

    companion object {
        fun fromName(name: String?): AppTextWeight =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NORMAL
    }
}
