package com.engemaa.fileflow.core.automation

/**
 * The free-space arithmetic a low-storage rule needs.
 *
 * Android stopped telling apps when storage is low, so a low-storage rule is checked on a
 * clock instead. The arithmetic lives here, away from the device, so what counts as "low"
 * can be tested without a phone that happens to be full.
 */
object AutomationStorage {

    /** One gigabyte, as the number he types is meant. */
    const val GIGABYTE = 1024L * 1024L * 1024L

    /** Whether [freeBytes] is under [gigabytes] of free space. */
    fun isLow(freeBytes: Long, gigabytes: Int): Boolean =
        freeBytes < gigabytes.coerceAtLeast(1) * GIGABYTE

    /** Free space in whole gigabytes, rounded down, for a message. */
    fun wholeGigabytes(freeBytes: Long): Long = (freeBytes / GIGABYTE).coerceAtLeast(0L)
}
