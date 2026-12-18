package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.secret.SecretFile
import com.engemaa.fileflow.core.secret.SecretFolder
import com.engemaa.fileflow.core.secret.SecretGesture
import com.engemaa.fileflow.core.secret.SecretIndex
import com.engemaa.fileflow.core.secret.SecretPayloads
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Where the hidden folders actually live on the device.
 *
 * The list is one small JSON file and the bytes are under the app's own files directory,
 * which no other app can read and no permission can revoke. That is exactly why the screen
 * says the contents go with the app if it is uninstalled: they are the app's own data, not
 * the phone's.
 */
class SecretStore(context: Context) : SecretIndex, SecretPayloads {

    private val appContext = context.applicationContext

    private val root: File
        get() = File(appContext.filesDir, DIRECTORY).apply { mkdirs() }

    private val listFile: File
        get() = File(root, "folders.json")

    override fun all(): List<SecretFolder> = read()

    override fun add(folder: SecretFolder) {
        val folders = read().filterNot { it.id == folder.id } + folder
        write(folders)
    }

    override fun remove(id: String) {
        write(read().filterNot { it.id == id })
    }

    override fun write(id: String, path: String, input: InputStream): Long {
        val target = fileFor(id, path)
        target.parentFile?.mkdirs()
        var written = 0L
        target.outputStream().use { output ->
            val buffer = ByteArray(BUFFER)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                output.write(buffer, 0, read)
                written += read
            }
        }
        return written
    }

    override fun read(id: String, path: String): InputStream = FileInputStream(fileFor(id, path))

    override fun contents(id: String): List<SecretFile> {
        val base = File(root, id)
        if (!base.isDirectory) return emptyList()
        return base.walkTopDown()
            .filter { it.isFile }
            .map { file -> SecretFile(path = file.relativeTo(base).invariantSeparatorsPath, size = file.length()) }
            .toList()
    }

    override fun drop(id: String, path: String) {
        val file = fileFor(id, path)
        file.delete()
        // Folders that only held that file go too, so a hidden folder is never a tree of
        // empty folders once its files are back out.
        var parent = file.parentFile
        val top = File(root, id)
        while (parent != null && parent != top && parent.list()?.isEmpty() == true) {
            parent.delete()
            parent = parent.parentFile
        }
    }

    override fun clear(id: String) {
        File(root, id).deleteRecursively()
    }

    private fun fileFor(id: String, path: String): File {
        val clean = path.trimStart('/').split('/').filter { it.isNotEmpty() && it != ".." }
        return clean.fold(File(root, id)) { parent, part -> File(parent, part) }
    }

    private fun read(): List<SecretFolder> {
        val text = try {
            if (listFile.exists()) listFile.readText() else ""
        } catch (error: Exception) {
            ""
        }
        if (text.isBlank()) return emptyList()
        return try {
            decode(text)
        } catch (error: Exception) {
            emptyList()
        }
    }

    private fun write(folders: List<SecretFolder>) {
        try {
            listFile.writeText(encode(folders))
        } catch (error: Exception) {
            // Nothing to say to the screen: a list that could not be written is one that
            // will be read back as it was, and the caller reports the hide itself.
        }
    }

    private fun encode(folders: List<SecretFolder>): String = buildString {
        append("[")
        folders.forEachIndexed { index, folder ->
            if (index > 0) append(",")
            append("{")
            append("\"id\":\"").append(escape(folder.id)).append("\",")
            append("\"name\":\"").append(escape(folder.name)).append("\",")
            append("\"path\":\"").append(escape(folder.originalPath)).append("\",")
            append("\"original\":\"").append(escape(folder.originalName)).append("\",")
            append("\"hash\":\"").append(escape(folder.passphraseHash)).append("\",")
            append("\"salt\":\"").append(escape(folder.salt)).append("\",")
            append("\"gesture\":\"").append(folder.gesture.name).append("\",")
            append("\"tap\":\"").append(escape(folder.tapFileName.orEmpty())).append("\",")
            append("\"files\":").append(folder.files).append(",")
            append("\"bytes\":").append(folder.bytes).append(",")
            append("\"hiddenAt\":").append(folder.hiddenAt)
            append("}")
        }
        append("]")
    }

    private fun decode(text: String): List<SecretFolder> {
        val array = org.json.JSONArray(text)
        val folders = mutableListOf<SecretFolder>()
        for (index in 0 until array.length()) {
            val row = array.getJSONObject(index)
            folders += SecretFolder(
                id = row.getString("id"),
                name = row.getString("name"),
                originalPath = row.getString("path"),
                originalName = row.getString("original"),
                passphraseHash = row.getString("hash"),
                salt = row.getString("salt"),
                gesture = runCatching { SecretGesture.valueOf(row.getString("gesture")) }
                    .getOrDefault(SecretGesture.DOUBLE_TAP),
                tapFileName = row.optString("tap").takeIf { it.isNotEmpty() },
                files = row.optInt("files"),
                bytes = row.optLong("bytes"),
                hiddenAt = row.optLong("hiddenAt"),
            )
        }
        return folders
    }

    private fun escape(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")

    private companion object {
        const val DIRECTORY = "secret-folders"
        const val BUFFER = 8 * 1024
    }
}
