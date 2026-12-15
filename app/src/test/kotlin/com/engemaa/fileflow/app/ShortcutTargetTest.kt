package com.engemaa.fileflow.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/**
 * The launcher's shortcuts, read from the file the manifest points at.
 *
 * The claim each shortcut makes is that it opens its own place rather than the app's front
 * door. That is two things: the intent it carries has to resolve back to a place, and the
 * intent has to reach this app at all. Both are checked here for every shortcut in the
 * file, so a shortcut added without a place behind it fails the build instead of doing
 * nothing on his phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShortcutTargetTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private data class Shortcut(val id: String, val action: String, val extra: String?)

    /** Every shortcut in res/xml/shortcuts.xml, in file order. */
    private fun shortcutsInTheFile(): List<Shortcut> {
        val parser = context.resources.getXml(R.xml.shortcuts)
        val found = mutableListOf<Shortcut>()
        var id: String? = null
        var action: String? = null
        var extra: String? = null
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "shortcut" -> {
                        id = parser.getAttributeValue(ANDROID, "shortcutId")
                        action = null
                        extra = null
                    }

                    "intent" -> action = parser.getAttributeValue(ANDROID, "action")

                    "extra" -> if (parser.getAttributeValue(ANDROID, "name") == ShortcutTarget.EXTRA) {
                        extra = parser.getAttributeValue(ANDROID, "value")
                    }
                }

                XmlPullParser.END_TAG -> if (parser.name == "shortcut") {
                    val shortcutId = id
                    val shortcutAction = action
                    if (shortcutId != null && shortcutAction != null) {
                        found += Shortcut(shortcutId, shortcutAction, extra)
                    }
                    id = null
                }
            }
            parser.next()
        }
        return found
    }

    private fun intentOf(shortcut: Shortcut) = Intent(shortcut.action).apply {
        shortcut.extra?.let { putExtra(ShortcutTarget.EXTRA, it) }
    }

    @Test
    fun `every shortcut in the file names a place of its own`() {
        val shortcuts = shortcutsInTheFile()
        assertTrue("the file holds shortcuts", shortcuts.isNotEmpty())

        shortcuts.forEach { shortcut ->
            val target = ShortcutTarget.of(intentOf(shortcut))
            assertNotNull(
                "the shortcut " + shortcut.id + " resolves to a place (action " + shortcut.action + ")",
                target,
            )
            assertEquals(
                "the shortcut " + shortcut.id + " opens the place it is named after",
                shortcut.id,
                target!!.id,
            )
        }
        assertEquals(
            "no two shortcuts open the same place",
            shortcuts.size,
            shortcuts.map { it.id }.distinct().size,
        )
    }

    @Test
    fun `every place has a shortcut, so none of them is a dead end`() {
        val ids = shortcutsInTheFile().map { it.id }.toSet()
        ShortcutTarget.entries.forEach { target ->
            assertTrue("there is a shortcut for " + target.id, target.id in ids)
        }
    }

    @Test
    fun `each shortcut's intent resolves to this app's main screen`() {
        val expected = ComponentName(context, MainActivity::class.java)
        shortcutsInTheFile().forEach { shortcut ->
            val resolved = context.packageManager
                .queryIntentActivities(intentOf(shortcut), 0)
                .map { it.activityInfo }
            assertEquals(
                "the intent of " + shortcut.id + " resolves to one screen: " + resolved.map { it.name },
                1,
                resolved.size,
            )
            assertEquals(
                "and that screen is MainActivity",
                expected.className,
                resolved.single().name,
            )
        }
    }

    @Test
    fun `the manifest points the launcher at the shortcut file`() {
        val info = context.packageManager.getActivityInfo(
            ComponentName(context, MainActivity::class.java),
            PackageManager.GET_META_DATA,
        )
        assertEquals(
            "android.app.shortcuts names res/xml/shortcuts.xml",
            R.xml.shortcuts,
            info.metaData?.getInt("android.app.shortcuts"),
        )
    }

    private companion object {
        const val ANDROID = "http://schemas.android.com/apk/res/android"
    }
}
