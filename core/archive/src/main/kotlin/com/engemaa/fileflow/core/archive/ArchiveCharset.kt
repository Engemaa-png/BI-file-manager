package com.engemaa.fileflow.core.archive

import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/**
 * Which character set the names inside an old ZIP are read in.
 *
 * A ZIP entry carries a flag saying its name is UTF-8. Almost everything made in the last
 * fifteen years sets it, and those archives need nothing from this. An older one does not,
 * and its names are then bytes with no declared meaning: a name written on a Windows machine
 * in Russian reads as rubbish if it is taken as UTF-8. That is what he saw - a folder of
 * files whose names are a row of question marks - and this is the answer to it.
 *
 * The list is short on purpose. Each one is a guess about the machine that wrote the
 * archive, so the app offers the guesses that cover most of them rather than every charset
 * the platform happens to know. Windows-1252 is also what DOS names mostly look like once
 * the accents are the only difference, and it is offered in place of CP437 because Android
 * does not always ship CP437 - [usable] is what the screen shows, so a phone without a
 * charset never offers a choice that cannot be honoured.
 */
enum class ArchiveCharset(val label: String, val charsetName: String) {

    /** What a modern ZIP says it is, and the right answer for almost every archive. */
    UTF8("UTF-8", "UTF-8"),

    /** Western European names from before the UTF-8 flag: accents, not letters with tails. */
    WINDOWS_1252("Western (1252)", "windows-1252"),

    /** Cyrillic names from a Windows machine, which is the common case for an old ZIP. */
    WINDOWS_1251("Cyrillic (1251)", "windows-1251"),

    /** Cyrillic names from a DOS machine. */
    DOS_CYRILLIC("Cyrillic (DOS)", "IBM866"),

    /** The one charset every platform has: it never fails, it only guesses wrongly. */
    LATIN_1("Latin-1", "ISO-8859-1"),
    ;

    /**
     * The charset itself, or null when this phone does not have it.
     *
     * Asked rather than assumed: a charset named in an enum is not a charset the runtime
     * can produce, and an unsupported one throws instead of answering.
     */
    fun charsetOrNull(): Charset? = runCatching { Charset.forName(charsetName) }.getOrNull()

    /** The charset, falling back to UTF-8 when the phone does not have this one. */
    fun charset(): Charset = charsetOrNull() ?: StandardCharsets.UTF_8

    companion object {

        /** The choices that can actually be used here, in the order they are offered. */
        fun usable(): List<ArchiveCharset> = entries.filter { it.charsetOrNull() != null }

        /** The choice stored under [name], or UTF-8 when there is none or it is gone. */
        fun ofName(name: String?): ArchiveCharset =
            entries.firstOrNull { it.name == name } ?: UTF8

        /**
         * Whether a name read as UTF-8 looks like it was written in something else.
         *
         * This is what lets the app say "these names look wrong, try another charset"
         * instead of leaving him with a folder of question marks and no explanation. A name
         * that came out with the replacement character, or with the control range that a
         * DOS byte turns into, is the tell.
         */
        fun looksMisread(name: String): Boolean =
            name.contains('\uFFFD') || name.any { it.code in 0x80..0x9F }
    }
}
