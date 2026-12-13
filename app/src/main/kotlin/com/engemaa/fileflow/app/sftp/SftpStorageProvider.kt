package com.engemaa.fileflow.app.sftp

import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import java.io.InputStream
import java.io.OutputStream
import org.apache.sshd.client.SshClient
import org.apache.sshd.client.session.ClientSession
import org.apache.sshd.sftp.client.SftpClient
import org.apache.sshd.sftp.client.SftpClientFactory

/**
 * Where the host key a server offers is remembered.
 *
 * The provider asks this before it trusts anything: a key it has never seen is
 * accepted and written down, the same key is accepted, and a different one is
 * refused. The store behind it is the saved connection, so a key is remembered per
 * connection, not per app.
 */
interface HostKeyTrust {
    fun remembered(): String?
    fun accept(fingerprint: String)
}

/**
 * A server, seen through the same contract as the phone's own storage.
 *
 * Read-only for now, and it says so through [capabilities] rather than throwing at
 * the moment he tries to write: the browser reads that before it offers an action,
 * so nothing here pretends to be able to upload, rename or delete yet.
 *
 * The connection is opened on first use and kept until [close]. Every call goes
 * through one session, because opening an SSH session per folder would be slow and
 * would hammer the server with logins.
 */
class SftpStorageProvider(
    private val host: String,
    private val port: Int,
    private val user: String,
    private val password: String,
    private val trust: HostKeyTrust,
) : StorageProvider, AutoCloseable {

    private var client: SshClient? = null
    private var session: ClientSession? = null
    private var sftp: SftpClient? = null

    override val providerId: String = PROVIDER_ID

    override suspend fun capabilities(fileId: String?): ProviderCapabilities =
        ProviderCapabilities.ReadOnly

    override suspend fun list(parentId: String): List<StorageFile> {
        val path = SftpPaths.normalise(parentId)
        val entries = try {
            sftp().readDir(path)
        } catch (error: Exception) {
            throw SftpErrors.map(error)
        }
        return entries
            .mapNotNull { entry ->
                val name = entry.filename
                if (name == "." || name == "..") return@mapNotNull null
                val attributes = entry.attributes
                val directory = attributes.isDirectory
                StorageFile(
                    id = SftpPaths.join(path, name),
                    name = name,
                    parentId = path,
                    isDirectory = directory,
                    size = if (directory) null else attributes.size,
                    modifiedAt = attributes.modifyTime?.toMillis()?.takeIf { it > 0L },
                    mimeType = null,
                    providerId = PROVIDER_ID,
                )
            }
            .sortedWith(compareByDescending<StorageFile> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    override suspend fun get(fileId: String): StorageFile? {
        val path = SftpPaths.normalise(fileId)
        val attributes = try {
            sftp().stat(path)
        } catch (error: Exception) {
            return null
        }
        val directory = attributes.isDirectory
        return StorageFile(
            id = path,
            name = SftpPaths.nameOf(path),
            parentId = SftpPaths.parentOf(path),
            isDirectory = directory,
            size = if (directory) null else attributes.size,
            modifiedAt = attributes.modifyTime?.toMillis()?.takeIf { it > 0L },
            mimeType = null,
            providerId = PROVIDER_ID,
        )
    }

    override suspend fun openRead(fileId: String): InputStream = try {
        sftp().read(SftpPaths.normalise(fileId))
    } catch (error: Exception) {
        throw SftpErrors.map(error)
    }

    override suspend fun createDirectory(parentId: String, name: String): StorageFile =
        notYet("make a folder on the server")

    override suspend fun rename(fileId: String, newName: String): StorageFile =
        notYet("rename anything on the server")

    override suspend fun delete(fileId: String) {
        notYet<Unit>("delete anything on the server")
    }

    override suspend fun openWrite(
        parentId: String,
        name: String,
        mimeType: String?,
    ): OutputStream = notYet("put a file on the server")

    private fun <T> notYet(action: String): T = throw StorageException(
        StorageErrorKind.NOT_SUPPORTED,
        "This version can look at the server but cannot " + action + " yet.",
    )

    /**
     * Opens the connection, checking the host key before the password is used.
     *
     * The order matters: the key is verified while the session is being set up, so a
     * server that is not the one expected never receives the password at all.
     */
    private fun sftp(): SftpClient {
        sftp?.let { return it }
        val sshClient = SshClient.setUpDefaultClient()
        sshClient.serverKeyVerifier = org.apache.sshd.client.keyverifier.ServerKeyVerifier { _, _, key ->
            val fingerprint = SftpFingerprints.of(key.encoded)
            when (SftpHostKeys.decide(trust.remembered(), fingerprint)) {
                HostKeyDecision.CHANGED -> throw StorageException(
                    StorageErrorKind.PERMISSION_DENIED,
                    SftpHostKeys.refusal(trust.remembered().orEmpty(), fingerprint),
                )
                HostKeyDecision.FIRST_TIME -> {
                    trust.accept(fingerprint)
                    true
                }
                HostKeyDecision.MATCH -> true
            }
        }
        sshClient.start()
        val newSession = try {
            sshClient.connect(user, host, port)
                .verify(CONNECT_TIMEOUT_MILLIS)
                .session
        } catch (error: Exception) {
            runCatching { sshClient.stop() }
            throw SftpErrors.unreachable(error)
        }
        newSession.addPasswordIdentity(password)
        try {
            newSession.auth().verify(AUTH_TIMEOUT_MILLIS)
        } catch (error: Exception) {
            runCatching { newSession.close() }
            runCatching { sshClient.stop() }
            throw SftpErrors.map(error)
        }
        val channel = SftpClientFactory.instance().createSftpClient(newSession)
        client = sshClient
        session = newSession
        sftp = channel
        return channel
    }

    override fun close() {
        runCatching { sftp?.close() }
        runCatching { session?.close() }
        runCatching { client?.stop() }
        sftp = null
        session = null
        client = null
    }

    companion object {
        const val PROVIDER_ID = "sftp"
        private const val CONNECT_TIMEOUT_MILLIS = 15_000L
        private const val AUTH_TIMEOUT_MILLIS = 20_000L
    }
}
