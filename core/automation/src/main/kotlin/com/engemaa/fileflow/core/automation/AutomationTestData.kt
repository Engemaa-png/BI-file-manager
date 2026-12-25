package com.engemaa.fileflow.core.automation

import java.time.Instant

/**
 * A fake folder that answers a rule honestly.
 *
 * The point of the test data is not to show a rule working, it is to show what decides the
 * answer. A set where everything matches makes every rule look right, so this one holds the
 * cases that separate a good rule from a wrong one: files that match, files that just miss a
 * boundary by a day or a byte, two copies of the same content, two different files that want
 * the same name, and an empty folder. It is a folder he can point a rule at without touching
 * anything of his own, which is also the safest way to learn the language.
 */
object AutomationTestData {

    /** The folder the fake files pretend to live in, unless he has a real one in mind. */
    const val FOLDER = "/test data/Download"

    /** The empty folder in the set, which is what a rule about "everything here" trips on. */
    const val EMPTY_FOLDER = "/test data/Empty"

    /**
     * The set, with [folder] as the place the files sit.
     *
     * Every entry says in its name what it is for, because the list is read by a person
     * deciding whether the rule he wrote catches the right things.
     */
    fun files(
        folder: String = FOLDER,
        now: Instant = Instant.now(),
    ): List<AutomationFile> {
        fun at(days: Long): Long = now.minusSeconds(days * 24 * 3600).toEpochMilli()
        fun file(
            name: String,
            size: Long,
            days: Long,
            hash: String? = null,
        ) = AutomationFile(
            id = folder.trimEnd('/') + "/" + name,
            name = name,
            folderPath = folder,
            size = size,
            modifiedAt = at(days),
            contentHash = hash,
        )
        val megabyte = 1024L * 1024
        return listOf(
            // The plain case: old enough, big enough, the extension the rule is usually about.
            file("old-app.apk", 8 * megabyte, days = 30),
            // Just inside a 7-day boundary, and just outside it.
            file("last-week.apk", 8 * megabyte, days = 7),
            file("six-days.apk", 8 * megabyte, days = 6),
            // Just inside and just outside a 10 MB boundary.
            file("just-over.apk", 10 * megabyte + 1, days = 30),
            file("just-under.apk", 10 * megabyte - 1, days = 30),
            // Two copies of the same content, and a third that differs by one byte.
            file("copy-one.apk", 4 * megabyte, days = 20, hash = "same-content"),
            file("copy-two.apk", 4 * megabyte, days = 10, hash = "same-content"),
            file("almost-copy.apk", 4 * megabyte + 1, days = 5, hash = "other-content"),
            // One series, so a group by the name's start has something to keep.
            file("photo-1.jpg", 2 * megabyte, days = 40),
            file("photo-2.jpg", 2 * megabyte, days = 3),
            // Two files that would land on the same name after a rename.
            file("report.pdf", megabyte, days = 15),
            file("report.pdf.bak", megabyte, days = 15),
            // Something that is not the type a rule usually wants, so a wrong rule shows it.
            file("notes.txt", 1024, days = 100),
            // A folder, which is not a file and must not be treated as one.
            AutomationFile(
                id = folder.trimEnd('/') + "/old-folder",
                name = "old-folder",
                folderPath = folder,
                isDirectory = true,
                size = 0,
                modifiedAt = at(60),
            ),
        )
    }

    /** The folders the set pretends to have: the one with the files, and one that is empty. */
    fun folders(folder: String = FOLDER): List<String> = listOf(folder, EMPTY_FOLDER)
}
