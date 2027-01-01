package com.engemaa.fileflow.feature.browser.list

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.ui.graphics.vector.ImageVector
import com.engemaa.fileflow.core.model.FileIconKey
import com.engemaa.fileflow.core.model.StorageFile

/** One place that decides which icon a file gets, so list and grid agree. */
internal object FileIcons {

    private val archives = setOf("zip", "7z", "tar", "rar")

    /**
     * The parts a split archive is written as: photos.z01, photos.zip, backup.7z.001.
     *
     * A part is the archive as far as he is concerned, so the menu that offers Extract offers
     * it for a part too.
     */
    private val splitPart = Regex(""".+\.(z\d{2,}|(7z|tar)\.\d{3,})$""", RegexOption.IGNORE_CASE)
    private val images = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "heic", "heif")
    private val videos = setOf("mp4", "mkv", "mov", "webm", "avi", "3gp")
    private val audio = setOf("mp3", "wav", "m4a", "ogg", "flac", "aac")
    private val documents = setOf("txt", "md", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv")

    fun isArchive(file: StorageFile): Boolean =
        !file.isDirectory &&
            (file.extension.lowercase() in archives || splitPart.matches(file.name))

    /** The picture for a chosen icon. */
    fun vectorFor(key: FileIconKey): ImageVector = when (key) {
        FileIconKey.FOLDER -> Icons.Default.Folder
        FileIconKey.DOCUMENT -> Icons.Default.Description
        FileIconKey.IMAGE -> Icons.Default.Image
        FileIconKey.MUSIC -> Icons.Default.AudioFile
        FileIconKey.VIDEO -> Icons.Default.Movie
        FileIconKey.ARCHIVE -> Icons.Default.FolderZip
        FileIconKey.PDF -> Icons.Default.PictureAsPdf
        FileIconKey.CODE -> Icons.Default.Code
        FileIconKey.STAR -> Icons.Default.Star
        FileIconKey.HEART -> Icons.Default.Favorite
        FileIconKey.BOOK -> Icons.Default.MenuBook
        FileIconKey.LOCK -> Icons.Default.Lock
    }

    /** The name shown in the icon picker. */
    fun label(key: FileIconKey): String = when (key) {
        FileIconKey.FOLDER -> "Folder"
        FileIconKey.DOCUMENT -> "Document"
        FileIconKey.IMAGE -> "Image"
        FileIconKey.MUSIC -> "Music"
        FileIconKey.VIDEO -> "Video"
        FileIconKey.ARCHIVE -> "Archive"
        FileIconKey.PDF -> "PDF"
        FileIconKey.CODE -> "Code"
        FileIconKey.STAR -> "Star"
        FileIconKey.HEART -> "Heart"
        FileIconKey.BOOK -> "Book"
        FileIconKey.LOCK -> "Lock"
    }

    fun forFile(file: StorageFile, chosen: FileIconKey? = null): ImageVector {
        if (chosen != null) return vectorFor(chosen)
        if (file.isDirectory) return Icons.Default.Folder
        val extension = file.extension.lowercase()
        return when {
            extension in archives -> Icons.Default.FolderZip
            extension in images -> Icons.Default.Image
            extension in videos -> Icons.Default.Movie
            extension in audio -> Icons.Default.AudioFile
            extension == "pdf" -> Icons.Default.PictureAsPdf
            extension in documents -> Icons.Default.Description
            else -> Icons.AutoMirrored.Filled.InsertDriveFile
        }
    }
}
