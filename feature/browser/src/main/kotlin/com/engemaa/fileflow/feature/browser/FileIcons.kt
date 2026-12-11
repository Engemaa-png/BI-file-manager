package com.engemaa.fileflow.feature.browser

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.ui.graphics.vector.ImageVector
import com.engemaa.fileflow.core.model.StorageFile

/** One place that decides which icon a file gets, so list and grid agree. */
internal object FileIcons {

    private val archives = setOf("zip")
    private val images = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "heic", "heif")
    private val videos = setOf("mp4", "mkv", "mov", "webm", "avi", "3gp")
    private val audio = setOf("mp3", "wav", "m4a", "ogg", "flac", "aac")
    private val documents = setOf("txt", "md", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv")

    fun isArchive(file: StorageFile): Boolean =
        !file.isDirectory && file.extension.lowercase() in archives

    fun forFile(file: StorageFile): ImageVector {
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
