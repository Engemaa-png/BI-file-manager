package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.feature.browser.dialogs.ICON_PICTURE_DIRECTORY
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.data.IconStore

/**
 * A backup that carries the pictures chosen for icons.
 *
 * The json cannot hold a picture, so a backup that holds icons is a zip: the json entry names
 * each picture's entry beside it, and bringing the backup back puts the pictures in the app's
 * own folder again and points the icons at their new copies. A path on this phone is not a
 * path on the next one, so a backup that only carried the old path would come back with icons
 * that point at nothing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppBackupZipTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var picture: File

    @Before
    fun setUp() {
        context.getSharedPreferences("catfe_icons", Context.MODE_PRIVATE).edit().clear().commit()
        val directory = File(context.filesDir, ICON_PICTURE_DIRECTORY).apply { mkdirs() }
        picture = File(directory, "cat.png")
        picture.writeBytes(byteArrayOf(1, 2, 3, 4, 5))
        IconStore(context).setExtensionIcon("png", FileIconChoice.Picture(picture.absolutePath))
    }

    @Test
    fun `a backup with icons is a zip, and the json is inside it`() {
        val bytes = AppBackup.writeZip(context, chosen = setOf(AppBackup.Part.ICONS))

        assertTrue("the backup is a zip", AppBackup.isZip(bytes))
        val json = AppBackup.jsonOf(bytes)
        assertTrue("the json is in the zip", json.contains("\"parts\""))
        assertEquals(listOf(AppBackup.Part.ICONS), AppBackup.partsIn(json))
        assertEquals(1, AppBackup.picturesIn(bytes).size)
    }

    @Test
    fun `the picture comes back, and the icon points at the copy`() {
        val bytes = AppBackup.writeZip(context, chosen = setOf(AppBackup.Part.ICONS))
        val json = AppBackup.jsonOf(bytes)
        val pictures = AppBackup.picturesIn(bytes)

        assertTrue("the zip holds a picture: " + pictures.keys, pictures.isNotEmpty())
        assertTrue("the json names it: " + json.take(400), json.contains("iconPictures"))
        // The phone this comes back on has the settings but not the file.
        picture.delete()
        context.getSharedPreferences("catfe_icons", Context.MODE_PRIVATE).edit().clear().commit()

        val result = AppBackup.restore(
            context = context,
            json = json,
            chosen = setOf(AppBackup.Part.ICONS),
            pictures = pictures,
        )

        assertFalse("the restore was refused", result.refused)
        val written = File(context.filesDir, ICON_PICTURE_DIRECTORY).listFiles().orEmpty()
            .filter { it.name.startsWith("restored-") }
        assertTrue("a picture was written into the app's own folder: " + written.map { it.name }, written.isNotEmpty())
        val restored = IconStore(context).overrides().byExtension["png"]
        assertTrue("the icon is a picture again", restored is FileIconChoice.Picture)
        val raw = context.getSharedPreferences("catfe_icons", Context.MODE_PRIVATE)
            .getString("extension_icons", null)
        val newPath = File((restored as FileIconChoice.Picture).uri)
        assertTrue("the picture was written again: " + raw, newPath.isFile)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5), newPath.readBytes())
    }

    @Test
    fun `a plain json backup is still read as it was`() {
        val text = AppBackup.write(context, chosen = setOf(AppBackup.Part.GENERAL))

        assertFalse(AppBackup.isZip(text.toByteArray()))
        assertEquals(text, AppBackup.jsonOf(text.toByteArray()))
        assertEquals(emptyMap<String, ByteArray>(), AppBackup.picturesIn(text.toByteArray()))
    }
}
