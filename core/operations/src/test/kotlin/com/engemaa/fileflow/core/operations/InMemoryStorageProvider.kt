package com.engemaa.fileflow.core.operations

import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * A provider that keeps everything in memory. Tests use it to exercise the
 * engine without Android, and it doubles as a reference for what a provider
 * has to implement.
 */
class InMemoryStorageProvider : StorageProvider {

    private class Node(
        val id: String,
        var name: String,
        var parentId: String?,
        val isDirectory: Boolean,
        var content: ByteArray,
        var modifiedAt: Long,
    )

    private val nodes = LinkedHashMap<String, Node>()
    private var counter = 0

    /** Ids whose reads fail, so partial-failure reporting can be tested. */
    val failingReads: MutableSet<String> = mutableSetOf()

    /** When true every write throws. */
    var failWrites: Boolean = false

    /** MIME type of the most recent write, so tests can check what was asked for. */
    var lastWriteMimeType: String? = null

    override val providerId: String = "memory"

    init {
        nodes[ROOT_ID] = Node(ROOT_ID, "", null, true, ByteArray(0), 0L)
    }

    fun addFolder(parentId: String, name: String): StorageFile = createDirectoryNow(parentId, name)

    fun addFile(parentId: String, name: String, content: String): StorageFile {
        val node = newNode(parentId, name, isDirectory = false, content = content.toByteArray())
        return node.toStorageFile()
    }

    fun contentOf(id: String): String = String(nodes.getValue(id).content)

    fun childNames(parentId: String): List<String> =
        nodes.values.filter { it.parentId == parentId }.map { it.name }

    fun idOf(parentId: String, name: String): String =
        nodes.values.first { it.parentId == parentId && it.name == name }.id

    fun exists(id: String): Boolean = nodes.containsKey(id)

    override suspend fun capabilities(fileId: String?): ProviderCapabilities = ProviderCapabilities()

    override suspend fun list(parentId: String): List<StorageFile> {
        if (!nodes.containsKey(parentId)) {
            throw StorageException(StorageErrorKind.NOT_FOUND, "No such folder: $parentId")
        }
        return nodes.values.filter { it.parentId == parentId }.map { it.toStorageFile() }
    }

    override suspend fun get(fileId: String): StorageFile? = nodes[fileId]?.toStorageFile()

    override suspend fun createDirectory(parentId: String, name: String): StorageFile =
        createDirectoryNow(parentId, name)

    override suspend fun rename(fileId: String, newName: String): StorageFile {
        val node = nodes[fileId] ?: throw StorageException(StorageErrorKind.NOT_FOUND, "No such item")
        node.name = newName
        node.modifiedAt = System.currentTimeMillis()
        return node.toStorageFile()
    }

    override suspend fun delete(fileId: String) {
        val node = nodes[fileId] ?: throw StorageException(StorageErrorKind.NOT_FOUND, "No such item")
        if (node.isDirectory) {
            nodes.values.filter { it.parentId == fileId }.forEach { delete(it.id) }
        }
        nodes.remove(fileId)
    }

    override suspend fun openRead(fileId: String): InputStream {
        if (fileId in failingReads) {
            throw StorageException(StorageErrorKind.UNKNOWN, "Simulated read failure")
        }
        val node = nodes[fileId] ?: throw StorageException(StorageErrorKind.NOT_FOUND, "No such file")
        return ByteArrayInputStream(node.content)
    }

    override suspend fun openWrite(parentId: String, name: String, mimeType: String?): OutputStream {
        if (failWrites) {
            throw StorageException(StorageErrorKind.PERMISSION_DENIED, "Simulated write failure")
        }
        lastWriteMimeType = mimeType
        val node = newNode(parentId, name, isDirectory = false, content = ByteArray(0))
        val buffer = ByteArrayOutputStream()
        return object : OutputStream() {
            override fun write(byte: Int) {
                buffer.write(byte)
            }

            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                buffer.write(bytes, offset, length)
            }

            override fun close() {
                node.content = buffer.toByteArray()
                buffer.close()
            }
        }
    }

    private fun createDirectoryNow(parentId: String, name: String): StorageFile =
        newNode(parentId, name, isDirectory = true, content = ByteArray(0)).toStorageFile()

    private fun newNode(
        parentId: String,
        name: String,
        isDirectory: Boolean,
        content: ByteArray,
    ): Node {
        val node = Node(
            id = "node-${counter++}",
            name = name,
            parentId = parentId,
            isDirectory = isDirectory,
            content = content,
            modifiedAt = counter.toLong(),
        )
        nodes[node.id] = node
        return node
    }

    private fun Node.toStorageFile() = StorageFile(
        id = id,
        name = name,
        parentId = parentId,
        isDirectory = isDirectory,
        size = if (isDirectory) null else content.size.toLong(),
        modifiedAt = modifiedAt,
        mimeType = null,
        providerId = providerId,
    )

    companion object {
        const val ROOT_ID = "root"
    }
}
