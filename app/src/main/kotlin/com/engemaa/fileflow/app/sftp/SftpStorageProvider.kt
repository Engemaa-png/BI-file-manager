package com.engemaa.fileflow.app.sftp

import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import java.io.InputStream
import java.io.OutputStream
import org.apache.sshd.client.SshClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.sshd.client.session.ClientSession
import org.apache.sshd.sftp.client.SftpClient
import org.apache.sshd.sftp.client.SftpClientFactory
import com.engemaa.fileflow.app.read
import com.engemaa.fileflow.core.automation.attempt
import com.engemaa.fileflow.core.model.Collection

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
 * It says what it can do through [capabilities] rather than throwing at the moment he
 * tries: the browser reads that before it offers an action, so a place that cannot
 * rename or delete does not offer those actions at all.
 *
 * The connection is opened on first use and kept until [close]. Every call goes
 * through one session, because opening an SSH session per folder would be slow and
 * would hammer the server with logins.
 */
/**
 * What a connection signs in with: a password, or a private key and the passphrase
 * that opens it. Exactly one of the two is used, so a refusal has one cause.
 */
data class SftpCredentials(
    val password: String? = null,
    val keyText: String? = null,
    val keyPassphrase: String? = null,
) {
    val usable: Boolean get() = password != null || keyText != null

    /** Deliberately says nothing about what it holds. */
    override fun toString(): String = "SftpCredentials(usable=$usable)"
}

class SftpStorageProvider(
    private val host: String,
    private val port: Int,
    private val user: String,
    private val credentials: SftpCredentials,
    private val trust: HostKeyTrust,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    /** Told when a sign-in actually succeeded, so a connection can be dated. */
    private val onOpened: (() -> Unit)? = null,
) : StorageProvider, AutoCloseable {

    private var client: SshClient? = null
    private var session: ClientSession? = null

    /** The account's home on this server, once the server has said where it is. */
    @Volatile
    private var home: String? = null
    private var sftp: SftpClient? = null

    /** One open or close at a time: two calls must never open two sessions or close one twice. */
    private val connectionLock = Any()

    /** Where a close runs: tearing a session down is network work, not drawing work. */
    private val closeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override val providerId: String = PROVIDER_ID

    override suspend fun capabilities(fileId: String?): ProviderCapabilities =
        ProviderCapabilities(
            canRead = true,
            canWrite = true,
            canCreateDirectory = true,
            canRename = true,
            canDelete = true,
            canUpload = true,
            canDownload = true,
            canSearch = false,
            supportsStreaming = true,
            supportsResume = false,
        )

    override suspend fun list(parentId: String): List<StorageFile> =
        withContext(ioDispatcher) { withinTheListingTime { listNow(parentId) } }

    /**
     * Runs one request against the server with an end to it.
     *
     * A blocking read cannot be cancelled from the outside, so a request that never comes
     * back is answered by dropping the session: that unblocks the read, and the screen is
     * told the server stopped answering instead of showing a spinner for ever.
     */
    private suspend fun <T> withinTheListingTime(request: suspend () -> T): T = try {
        kotlinx.coroutines.withTimeout(SftpTimeouts.LIST_MILLIS) { request() }
    } catch (timedOut: kotlinx.coroutines.TimeoutCancellationException) {
        closeNow()
        throw StorageException(
            StorageErrorKind.TIMEOUT,
            "The server stopped answering.",
            timedOut,
        )
    }

    /**
     * The account's home on this server, as the server itself answers.
     *
     * Asked once per connection, and forgotten when the connection is: it is what the
     * browser's "/" means, and a server that will not say gets the plain root as before.
     */
    private fun homePath(): String {
        home?.let { return it }
        val answered = runCatching { sftp().canonicalPath(".") }.getOrNull()
        val resolved = answered?.let { SftpPaths.normalise(it) }?.takeIf { it.isNotEmpty() }
        if (resolved == null) homeWasGuessed = true
        val settled = resolved ?: SftpPaths.ROOT
        home = settled
        return settled
    }

    /**
     * Whether the home had to be guessed because the server would not say.
     *
     * A guessed home is the server's own root, which is why a server that cannot answer
     * "realpath ." looks as if the app opens at the root. The screen says so rather than
     * leaving it unexplained.
     */
    var homeWasGuessed: Boolean = false
        private set

    override val startWasGuessed: Boolean get() = homeWasGuessed

    override suspend fun startIdFor(path: String): String? = withContext(ioDispatcher) {
        if (path.isBlank()) return@withContext SftpPaths.ROOT
        SftpHome.browserId(homePath(), path)
    }

    /** The server path a browser id means, with the home standing in for the app's "/". */
    private fun serverPath(id: String): String = SftpHome.serverPath(homePath(), id)

    private fun listNow(parentId: String): List<StorageFile> {
        val path = SftpPaths.normalise(parentId)
        val entries = try {
            sftp().readDir(serverPath(path))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            dropIfBroken(error)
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

    /**
     * Reads a folder as it arrives, so a directory with thousands of files fills the
     * screen in pieces instead of waiting for the last entry.
     *
     * MINA hands the entries over lazily, so this walks them and passes on a batch
     * every [BATCH_SIZE] entries rather than collecting the whole folder first.
     */
    override suspend fun listInBatches(
        parentId: String,
        onBatch: suspend (items: List<StorageFile>, last: Boolean) -> Unit,
    ) = withContext(ioDispatcher) { withinTheListingTime {
        val path = SftpPaths.normalise(parentId)
        val pending = ArrayList<StorageFile>(BATCH_SIZE)
        try {
            for (entry in sftp().readDir(serverPath(path))) {
                val name = entry.filename
                if (name == "." || name == "..") continue
                val attributes = entry.attributes
                val directory = attributes.isDirectory
                pending += StorageFile(
                    id = SftpPaths.join(path, name),
                    name = name,
                    parentId = path,
                    isDirectory = directory,
                    size = if (directory) null else attributes.size,
                    modifiedAt = attributes.modifyTime?.toMillis()?.takeIf { it > 0L },
                    mimeType = null,
                    providerId = PROVIDER_ID,
                )
                if (pending.size >= BATCH_SIZE) {
                    onBatch(pending.toList(), false)
                    pending.clear()
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            dropIfBroken(error)
            throw SftpErrors.map(error)
        }
        onBatch(pending.toList(), true)
    } }

    override suspend fun get(fileId: String): StorageFile? =
        withContext(ioDispatcher) { withinTheListingTime { getNow(fileId) } }

    private fun getNow(fileId: String): StorageFile? {
        val path = SftpPaths.normalise(fileId)
        val attributes = try {
            sftp().stat(serverPath(path))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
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

    override suspend fun openRead(fileId: String): InputStream =
        withContext(ioDispatcher) {
            try {
                sftp().read(serverPath(SftpPaths.normalise(fileId)))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                dropIfBroken(error)
                throw SftpErrors.map(error)
            }
        }

    override suspend fun createDirectory(parentId: String, name: String): StorageFile =
        withContext(ioDispatcher) { createDirectoryNow(parentId, name) }

    private fun createDirectoryNow(parentId: String, name: String): StorageFile {
        val path = SftpPaths.join(parentId, name)
        try {
            sftp().mkdir(serverPath(path))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            dropIfBroken(error)
            throw SftpErrors.map(error)
        }
        return getNow(path) ?: StorageFile(
            id = path,
            name = name,
            parentId = SftpPaths.normalise(parentId),
            isDirectory = true,
            size = null,
            modifiedAt = null,
            mimeType = null,
            providerId = PROVIDER_ID,
        )
    }

    override suspend fun rename(fileId: String, newName: String): StorageFile =
        withContext(ioDispatcher) { renameNow(fileId, newName) }

    private fun renameNow(fileId: String, newName: String): StorageFile {
        val from = SftpPaths.normalise(fileId)
        val to = SftpPaths.join(SftpPaths.parentOf(from), newName)
        try {
            sftp().rename(serverPath(from), serverPath(to))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            dropIfBroken(error)
            throw SftpErrors.map(error)
        }
        return getNow(to) ?: StorageFile(
            id = to,
            name = newName,
            parentId = SftpPaths.parentOf(to),
            isDirectory = false,
            size = null,
            modifiedAt = null,
            mimeType = null,
            providerId = PROVIDER_ID,
        )
    }

    override suspend fun delete(fileId: String) =
        withContext(ioDispatcher) { deleteNow(fileId) }

    private fun deleteNow(fileId: String) {
        val path = SftpPaths.normalise(fileId)
        try {
            // A folder is emptied first: SFTP's remove is for files, and rmdir only
            // removes an empty folder, so a folder with anything in it would fail
            // halfway and leave a half-deleted tree behind.
            val server = serverPath(path)
            val attributes = sftp().stat(server)
            if (attributes.isDirectory) deleteFolder(server) else sftp().remove(server)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            dropIfBroken(error)
            throw SftpErrors.map(error)
        }
    }

    private fun deleteFolder(path: String) {
        sftp().readDir(path).forEach { entry ->
            val name = entry.filename
            if (name == "." || name == "..") return@forEach
            val child = SftpPaths.join(path, name)
            if (entry.attributes.isDirectory) deleteFolder(child) else sftp().remove(child)
        }
        sftp().rmdir(path)
    }

    override suspend fun openWrite(
        parentId: String,
        name: String,
        mimeType: String?,
    ): OutputStream = withContext(ioDispatcher) {
        val path = SftpPaths.join(parentId, name)
        try {
            sftp().write(serverPath(path))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            dropIfBroken(error)
            throw SftpErrors.map(error)
        }
    }

    /**
     * Opens the connection, checking the host key before the password is used.
     *
     * The order matters: the key is verified while the session is being set up, so a
     * server that is not the one expected never receives the password at all.
     */
    private fun sftp(): SftpClient = synchronized(connectionLock) {
        val cached = sftp
        if (cached != null && cached.isOpen && session?.isOpen == true) return cached
        // A session that closed is not reusable, and keeping it would make every
        // later call fail for a reason that has nothing to do with what was asked.
        if (cached != null) closeNow()
        openConnection()
    }

    /** Forgets a connection that died, so the next call opens a fresh one. */
    private fun dropIfBroken(error: Throwable) {
        if (SftpErrors.isBrokenConnection(error) || session?.isOpen == false) closeNow()
    }

    private fun openConnection(): SftpClient {
        val sshClient = SshClient.setUpDefaultClient()
        sshClient.serverKeyVerifier = org.apache.sshd.client.keyverifier.ServerKeyVerifier { _, _, key ->
            val fingerprint = SftpFingerprints.of(key.encoded)
            when (SftpHostKeys.decide(trust.remembered(), fingerprint)) {
                HostKeyDecision.CHANGED -> throw StorageException(
                    StorageErrorKind.HOST_KEY_CHANGED,
                    SftpHostKeys.refusal(trust.remembered().orEmpty(), fingerprint),
                )
                HostKeyDecision.FIRST_TIME -> {
                    trust.accept(fingerprint)
                    true
                }
                HostKeyDecision.MATCH -> true
            }
        }
        // A session that sits idle for too long is treated as gone rather than
        // left to hang the next call on a socket that will never answer.
        org.apache.sshd.core.CoreModuleProperties.IDLE_TIMEOUT.set(
            sshClient,
            java.time.Duration.ofMillis(SftpTimeouts.IDLE_MILLIS),
        )
        val newSession = try {
            // Starting the client loads the library's own machinery, so it is inside the
            // guard too: a failure here is the server being unreachable in the app's terms,
            // not something that should take the app down with it.
            sshClient.start()
            connectWithOneRetry(sshClient)
        } catch (cancelled: CancellationException) {
            runCatching { sshClient.stop() }
            throw cancelled
        } catch (error: Throwable) {
            runCatching { sshClient.stop() }
            throw SftpErrors.unreachable(error)
        }

        when {
            credentials.keyText != null -> {
                val pairs = try {
                    readKeyPairs(credentials.keyText, credentials.keyPassphrase)
                } catch (cancelled: CancellationException) {
                    runCatching { newSession.close() }
                    runCatching { sshClient.stop() }
                    throw cancelled
                } catch (error: Throwable) {
                    runCatching { newSession.close() }
                    runCatching { sshClient.stop() }
                    throw StorageException(
                        StorageErrorKind.UNKNOWN,
                        "The kept key could not be read. If it has a passphrase, the " +
                            "passphrase may be wrong.",
                        error,
                    )
                }
                pairs.forEach { newSession.addPublicKeyIdentity(it) }
            }
            credentials.password != null -> newSession.addPasswordIdentity(credentials.password)
            else -> {
                runCatching { newSession.close() }
                runCatching { sshClient.stop() }
                throw StorageException(
                    StorageErrorKind.NOT_SUPPORTED,
                    "This server has nothing kept to sign in with.",
                )
            }
        }
        try {
            newSession.auth().verify(SftpTimeouts.AUTH_MILLIS)
            onOpened?.invoke()
        } catch (cancelled: CancellationException) {
            runCatching { newSession.close() }
            runCatching { sshClient.stop() }
            throw cancelled
        } catch (error: Throwable) {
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

    /**
     * Opens the connection, trying once more if it never opened at all.
     *
     * A retry here is only for a connection that failed: the password and the key
     * are offered after this, so a retry can never be a second failed login.
     */
    private fun connectWithOneRetry(sshClient: SshClient): ClientSession {
        var attempt = 1
        while (true) {
            try {
                return sshClient.connect(user, host, port)
                    .verify(SftpTimeouts.CONNECT_MILLIS)
                    .session
            } catch (error: Exception) {
                if (!SftpTimeouts.worthAnotherTry(attempt, connectionFailed = true)) throw error
                Thread.sleep(SftpTimeouts.delayBefore(attempt))
                attempt++
            }
        }
    }

    /**
     * Reads a private key out of the text the user imported, using the passphrase
     * when the key carries one. Nothing here writes the key or the passphrase
     * anywhere: both stay in memory for the length of the connection.
     */
    private fun readKeyPairs(keyText: String, passphrase: String?): Collection<java.security.KeyPair> =
        org.apache.sshd.common.config.keys.loader.openssh.OpenSSHKeyPairResourceParser.INSTANCE
            .loadKeyPairs(
                null,
                null,
                org.apache.sshd.common.config.keys.FilePasswordProvider { _, _, _ ->
                    passphrase.orEmpty()
                },
                java.io.StringReader(keyText),
            )

    /**
     * Closes the connection without making the caller wait for it.
     *
     * A screen going away calls this, and a screen goes away on the drawing thread. On a
     * server that is not answering, closing the session can sit there for seconds: on that
     * thread it is the app freezing, and a session torn down while it is still connecting is
     * how a server that does not load takes the app with it.
     */
    override fun close() {
        closeScope.launch { closeNow() }
    }

    /** Closes here and now. The tests use it, and so does a call that found the link dead. */
    internal fun closeNow() {
        synchronized(connectionLock) {
            runCatching { sftp?.close() }
            runCatching { session?.close() }
            runCatching { client?.stop() }
            sftp = null
            session = null
            client = null
            // A new connection may be a different account, so where its home is has to be
            // asked again rather than remembered.
            home = null
        }
    }

    companion object {
        const val PROVIDER_ID = "sftp"

        /** How many entries are handed on at a time while a folder is being read. */
        private const val BATCH_SIZE = 200
    }
}
