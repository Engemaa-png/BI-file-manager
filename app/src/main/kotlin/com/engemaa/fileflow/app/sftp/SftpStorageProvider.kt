package com.engemaa.fileflow.app.sftp

import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.HostKeyChangedException
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import java.io.Closeable
import java.io.FilterInputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

    /**
     * Writes [fingerprint] down as the remembered key, replacing [replacing]
     * (null on the first connection, the old spelling of the same key when a
     * remembered fingerprint is being brought up to date). Returns whether the
     * fingerprint is the one now remembered: if another connection pinned a
     * different key in the meantime, this returns false and the connection
     * being opened must not proceed on trust it never actually recorded.
     */
    fun accept(fingerprint: String, replacing: String?): Boolean
}

/**
 * What a connection signs in with: a password, or a private key and the passphrase
 * that opens it. The editor keeps one method at a time, so a refusal has one
 * cause; if both are ever handed in, both are offered, which is what a server
 * asking for a key and then a password (partial authentication) needs.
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

/**
 * A server, seen through the same contract as the phone's own storage.
 *
 * It says what it can do through [capabilities] rather than throwing at the moment he
 * tries: the browser reads that before it offers an action, so a place that cannot
 * rename or delete does not offer those actions at all.
 *
 * The connection is opened on first use and kept until [close]. Every call goes
 * through one session, because opening an SSH session per folder would be slow and
 * would hammer the server with logins. [providerId] names the saved connection,
 * not just the protocol: two servers are two places, and everything keyed by
 * place - the browser, the listing snapshot, favourites, tags - has to keep
 * them apart or one server's files are shown, and acted on, as another's.
 */
class SftpStorageProvider(
    private val host: String,
    private val port: Int,
    private val user: String,
    private val credentials: SftpCredentials,
    private val trust: HostKeyTrust,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    /** Told when a sign-in actually succeeded, so a connection can be dated. */
    private val onOpened: (() -> Unit)? = null,
    /** Which saved connection this is, so this server is its own place. */
    connectionId: String? = null,
) : StorageProvider, AutoCloseable {

    init {
        require(host.isNotBlank()) { "An SFTP connection needs a host." }
        require(user.isNotBlank()) { "An SFTP connection needs a user." }
        require(port in 1..65535) { "An SFTP port is between 1 and 65535." }
    }

    override val providerId: String =
        connectionId?.takeIf { it.isNotBlank() }?.let { "$PROVIDER_ID:$it" } ?: PROVIDER_ID

    @Volatile
    private var client: SshClient? = null

    @Volatile
    private var session: ClientSession? = null

    @Volatile
    private var sftp: SftpClient? = null

    /**
     * Which connection the fields above hold. Every open takes the next number,
     * and a close, a timeout or a dropped line only ever tears down the number
     * it belongs to - never a healthy connection opened after it.
     */
    @Volatile
    private var serial: Long = 0L

    /** The number the connection being opened right now will carry, or 0. */
    @Volatile
    private var openingSerial: Long = 0L

    private var nextSerial: Long = 0L

    /** The account's home on this server, once the server has said where it is. */
    @Volatile
    private var home: String? = null

    /**
     * Whether the home had to be guessed because the server would not say.
     *
     * A guessed home is the server's own root, which is why a server that cannot answer
     * "realpath ." looks as if the app opens at the root. The screen says so rather than
     * leaving it unexplained.
     */
    @Volatile
    var homeWasGuessed: Boolean = false
        private set

    override val startWasGuessed: Boolean get() = homeWasGuessed

    /** One open at a time: two calls must never open two sessions. */
    private val connectionLock = Any()

    /** Resolving the home is one question, asked once, however many callers arrive. */
    private val homeLock = Any()

    /** Where a close and the request watchdogs run: network work, not drawing work. */
    private val closeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    /** A live session and the number it carries. */
    private class Link(val sftp: SftpClient, val serial: Long)

    /** A session taken out of the fields, ready to be closed outside the lock. */
    private class Detached(
        val sftp: SftpClient?,
        val session: ClientSession?,
        val client: SshClient?,
    ) {
        fun close(immediately: Boolean) {
            runCatching { sftp?.close() }
            runCatching { session?.close(immediately) }
            runCatching { client?.stop() }
        }
    }

    /** Wraps a failure from the batch consumer, which is not the server's failure. */
    private class ConsumerFailure(cause: Throwable) : Exception(cause)

    override suspend fun capabilities(fileId: String?): ProviderCapabilities {
        val atRoot = fileId == null || SftpPaths.normalise(fileId) == SftpPaths.ROOT
        return ProviderCapabilities(
            canRead = true,
            canWrite = true,
            canCreateDirectory = true,
            // The top folder is the account's home; it is not renamed or deleted.
            canRename = !atRoot,
            canDelete = !atRoot,
            canUpload = true,
            canDownload = true,
            canSearch = false,
            supportsStreaming = true,
            supportsResume = false,
        )
    }

    override suspend fun list(parentId: String): List<StorageFile> {
        // A folder with many entries, or many links to look through, is a
        // long job rather than a stalled one: each entry is progress.
        val progress = AtomicLong(0L)
        return request(progress) { link -> listNow(link, parentId, progress) }
    }

    /**
     * Runs one request against the server with an end to it.
     *
     * Opening the connection comes first and is bounded by its own limits; the
     * stall limit below covers only the request itself, so a slow sign-in is
     * not counted against the folder being read. A blocking read cannot be
     * cancelled from the outside, so a request that stops answering is ended
     * by dropping its session from a watchdog - that unblocks the read, and
     * the screen is told the server stopped answering instead of showing a
     * spinner for ever. Work that arrives in pieces touches [progress] as it
     * goes, so only a genuine stall, never a long job, is cut off.
     */
    private suspend fun <T> request(
        progress: AtomicLong? = null,
        block: suspend (Link) -> T,
    ): T = withContext(ioDispatcher) {
        val link = link()
        val timedOut = AtomicBoolean(false)
        val watchdog = closeScope.launch {
            var seen = progress?.get() ?: 0L
            var lastChange = System.currentTimeMillis()
            while (true) {
                delay(WATCHDOG_STEP_MILLIS)
                val now = System.currentTimeMillis()
                val current = progress?.get() ?: 0L
                if (current != seen) {
                    seen = current
                    lastChange = now
                }
                if (now - lastChange >= SftpTimeouts.LIST_MILLIS) {
                    timedOut.set(true)
                    detach(link.serial, immediately = true)
                    break
                }
            }
        }
        try {
            block(link)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (consumer: ConsumerFailure) {
            throw consumer.cause ?: consumer
        } catch (error: Throwable) {
            if (timedOut.get()) {
                throw StorageException(
                    StorageErrorKind.TIMEOUT,
                    "The server stopped answering.",
                    error,
                )
            }
            dropIfBroken(error, link.serial)
            throw SftpErrors.map(error)
        } finally {
            watchdog.cancel()
        }
    }

    /**
     * The account's home on this server, as the server itself answers.
     *
     * Asked once per connection, and forgotten when the connection is: it is what the
     * browser's "/" means, and a server that will not say gets the plain root as before.
     * Only the question itself may fail soft: a connection that never opened is an
     * error to report, not a home to guess, or a refused sign-in would be retried
     * by the operation that asked and count as a second failed login.
     */
    private fun homePath(link: Link): String {
        home?.let { return it }
        synchronized(homeLock) {
            home?.let { return it }
            val answered = try {
                link.sftp.canonicalPath(".")
            } catch (error: Throwable) {
                if (SftpErrors.isBrokenConnection(error)) {
                    detach(link.serial, immediately = true)
                    throw SftpErrors.map(error)
                }
                null
            }
            val resolved = answered?.let { SftpPaths.normalise(it) }?.takeIf { it.isNotEmpty() }
            homeWasGuessed = resolved == null
            val settled = resolved ?: SftpPaths.ROOT
            home = settled
            return settled
        }
    }

    override suspend fun startIdFor(path: String): String? {
        if (path.isBlank()) return SftpPaths.ROOT
        return request { link ->
            val id = SftpHome.browserId(homePath(link), path) ?: return@request null
            // A starting folder that is gone, or is a file, has no id to open:
            // the browser falls back to the top folder and says why. A sign-in
            // that was refused is not that, and is reported as itself.
            val attributes = try {
                link.sftp.stat(serverPath(link, id))
            } catch (error: Throwable) {
                if (SftpErrors.map(error).kind == StorageErrorKind.NOT_FOUND) {
                    return@request null
                }
                throw error
            }
            if (attributes.isDirectory) id else null
        }
    }

    /** The server path a browser id means, with the home standing in for the app's "/". */
    private fun serverPath(link: Link, id: String): String =
        SftpHome.serverPath(homePath(link), id)

    private suspend fun listNow(
        link: Link,
        parentId: String,
        progress: AtomicLong,
    ): List<StorageFile> {
        val path = SftpPaths.normalise(parentId)
        val entries = mutableListOf<StorageFile>()
        readEntries(link, serverPath(link, path)) { entry ->
            progress.incrementAndGet()
            entryFile(link, path, entry)?.let { entries += it }
        }
        return entries.sortedWith(
            compareByDescending<StorageFile> { it.isDirectory }.thenBy { it.name.lowercase() },
        )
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
    ) {
        val progress = AtomicLong(0L)
        request(progress) { link ->
            val path = SftpPaths.normalise(parentId)
            val pending = ArrayList<StorageFile>(BATCH_SIZE)
            suspend fun deliver(last: Boolean) {
                progress.incrementAndGet()
                try {
                    onBatch(pending.toList(), last)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    throw ConsumerFailure(error)
                }
                pending.clear()
            }
            readEntries(link, serverPath(link, path)) { entry ->
                entryFile(link, path, entry)?.let { pending += it }
                if (pending.size >= BATCH_SIZE) deliver(false)
            }
            deliver(true)
        }
    }

    /**
     * Walks one directory on the server, closing the directory handle however
     * the walk ends. Abandoning the iterator without closing it leaks a handle
     * on the server for every cancelled listing.
     */
    private suspend inline fun readEntries(
        link: Link,
        serverPath: String,
        onEntry: suspend (SftpClient.DirEntry) -> Unit,
    ) {
        val iterator = link.sftp.readDir(serverPath).iterator()
        try {
            while (iterator.hasNext()) {
                onEntry(iterator.next())
            }
        } finally {
            (iterator as? Closeable)?.let { runCatching { it.close() } }
        }
    }

    /**
     * One listed entry as a file, or null for "." / ".." and for a name no
     * folder can hold. A link is shown as what it points at - a link to a
     * folder opens like a folder - and a broken link as the file it appears
     * to be, so it can still be deleted.
     */
    private fun entryFile(
        link: Link,
        parentPath: String,
        entry: SftpClient.DirEntry,
    ): StorageFile? {
        val name = entry.filename
        if (name == "." || name == ".." || !SftpPaths.isValidName(name)) return null
        val id = SftpPaths.join(parentPath, name)
        val attributes = entry.attributes
        val shown = if (attributes.isSymbolicLink) {
            runCatching { link.sftp.stat(serverPath(link, id)) }.getOrNull() ?: attributes
        } else {
            attributes
        }
        return StorageFile(
            id = id,
            name = name,
            parentId = parentPath,
            isDirectory = shown.isDirectory,
            size = if (shown.isDirectory) null else shown.size,
            modifiedAt = shown.modifyTime?.toMillis()?.takeIf { it > 0L },
            mimeType = null,
            providerId = providerId,
        )
    }

    override suspend fun get(fileId: String): StorageFile? =
        request { link -> getNow(link, fileId) }

    /**
     * One entry by id, or null when it is not there. Only "not there" is null:
     * a refused sign-in, a changed host key or a dead line are errors, and
     * reporting them as a missing file sends every caller looking in the
     * wrong place.
     */
    private fun getNow(link: Link, fileId: String): StorageFile? {
        val path = SftpPaths.normalise(fileId)
        val server = serverPath(link, path)
        val attributes = try {
            link.sftp.lstat(server)
        } catch (error: Throwable) {
            if (SftpErrors.map(error).kind == StorageErrorKind.NOT_FOUND) return null
            throw error
        }
        val shown = if (attributes.isSymbolicLink) {
            runCatching { link.sftp.stat(server) }.getOrNull() ?: attributes
        } else {
            attributes
        }
        return StorageFile(
            id = path,
            name = SftpPaths.nameOf(path),
            parentId = SftpPaths.parentOf(path),
            isDirectory = shown.isDirectory,
            size = if (shown.isDirectory) null else shown.size,
            modifiedAt = shown.modifyTime?.toMillis()?.takeIf { it > 0L },
            mimeType = null,
            providerId = providerId,
        )
    }

    override suspend fun openRead(fileId: String): InputStream =
        request { link ->
            val server = serverPath(link, SftpPaths.normalise(fileId))
            val attributes = link.sftp.stat(server)
            if (attributes.isDirectory || attributes.isOther) {
                throw StorageException(
                    StorageErrorKind.NOT_SUPPORTED,
                    "That cannot be opened as a file.",
                )
            }
            MappedInputStream(link.sftp.read(server), link.serial)
        }

    override suspend fun createDirectory(parentId: String, name: String): StorageFile {
        requireValidName(name)
        return request { link ->
            val path = SftpPaths.join(parentId, name)
            if (existsNow(link, path)) throw nameConflict()
            link.sftp.mkdir(serverPath(link, path))
            runCatching { getNow(link, path) }.getOrNull() ?: StorageFile(
                id = path,
                name = name,
                parentId = SftpPaths.normalise(parentId),
                isDirectory = true,
                size = null,
                modifiedAt = null,
                mimeType = null,
                providerId = providerId,
            )
        }
    }

    override suspend fun rename(fileId: String, newName: String): StorageFile {
        requireValidName(newName)
        val from = SftpPaths.normalise(fileId)
        if (from == SftpPaths.ROOT) {
            throw StorageException(
                StorageErrorKind.NOT_SUPPORTED,
                "The top folder on a server cannot be renamed.",
            )
        }
        return request { link ->
            val to = SftpPaths.join(SftpPaths.parentOf(from), newName)
            if (to == from) {
                return@request getNow(link, from) ?: throw StorageException(
                    StorageErrorKind.NOT_FOUND,
                    "That is not on the server any more.",
                )
            }
            // Renaming onto a name that is taken is refused here, plainly,
            // rather than left to the server: some overwrite the other file.
            if (existsNow(link, to)) throw nameConflict()
            val wasDirectory = runCatching {
                link.sftp.lstat(serverPath(link, from)).isDirectory
            }.getOrDefault(false)
            link.sftp.rename(serverPath(link, from), serverPath(link, to))
            runCatching { getNow(link, to) }.getOrNull() ?: StorageFile(
                id = to,
                name = newName,
                parentId = SftpPaths.parentOf(to),
                isDirectory = wasDirectory,
                size = null,
                modifiedAt = null,
                mimeType = null,
                providerId = providerId,
            )
        }
    }

    override suspend fun delete(fileId: String) {
        val path = SftpPaths.normalise(fileId)
        if (path == SftpPaths.ROOT) {
            throw StorageException(
                StorageErrorKind.NOT_SUPPORTED,
                "The top folder on a server cannot be deleted.",
            )
        }
        val progress = AtomicLong(0L)
        request(progress) { link -> deleteNow(link, path, progress) }
    }

    /**
     * Deletes a file, a link, or a folder with everything in it.
     *
     * lstat, never stat: a link is deleted as a link. Following it would empty
     * the folder it points at - possibly outside the home - and then fail on
     * the link itself, leaving the damage done and the link still there. A
     * folder is emptied first because SFTP removes only empty folders, and
     * the walk is a stack rather than recursion so a deep tree cannot take
     * the app down with it. Each folder's entries are collected and its
     * handle closed before anything inside it is removed.
     */
    private suspend fun deleteNow(link: Link, path: String, progress: AtomicLong) {
        val server = serverPath(link, path)
        val attributes = link.sftp.lstat(server)
        if (!attributes.isDirectory) {
            link.sftp.remove(server)
            return
        }
        val folders = ArrayDeque<String>()
        val emptied = mutableListOf<String>()
        folders.addLast(server)
        while (folders.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val folder = folders.removeLast()
            emptied += folder
            val children = mutableListOf<Pair<String, Boolean>>()
            readEntries(link, folder) { entry ->
                val name = entry.filename
                if (name == "." || name == ".." || !SftpPaths.isValidName(name)) {
                    return@readEntries
                }
                // Entry attributes describe the entry itself, so a link to a
                // folder is a file here and is removed as a link below.
                progress.incrementAndGet()
                children += SftpPaths.join(folder, name) to entry.attributes.isDirectory
            }
            for ((child, isDirectory) in children) {
                currentCoroutineContext().ensureActive()
                progress.incrementAndGet()
                if (isDirectory) folders.addLast(child) else link.sftp.remove(child)
            }
        }
        // Deepest first: a folder goes only once everything under it has gone.
        for (folder in emptied.asReversed()) {
            currentCoroutineContext().ensureActive()
            progress.incrementAndGet()
            link.sftp.rmdir(folder)
        }
    }

    override suspend fun openWrite(
        parentId: String,
        name: String,
        mimeType: String?,
    ): OutputStream {
        requireValidName(name)
        return request { link ->
            val path = SftpPaths.join(parentId, name)
            MappedOutputStream(link.sftp.write(serverPath(link, path)), link.serial)
        }
    }

    /**
     * Whether a name is taken, spelled exactly. A server's names are
     * case-sensitive, so "file.txt" beside "File.txt" is a different file,
     * not a clash.
     */
    override suspend fun exists(parentId: String, name: String): Boolean {
        if (!SftpPaths.isValidName(name)) return false
        return request { link -> existsNow(link, SftpPaths.join(parentId, name)) }
    }

    private fun existsNow(link: Link, path: String): Boolean = try {
        link.sftp.lstat(serverPath(link, path))
        true
    } catch (error: Throwable) {
        if (SftpErrors.map(error).kind == StorageErrorKind.NOT_FOUND) false else throw error
    }

    private fun requireValidName(name: String) {
        if (!SftpPaths.isValidName(name)) {
            throw StorageException(
                StorageErrorKind.INVALID_NAME,
                "That name cannot be used on a server.",
            )
        }
    }

    private fun nameConflict() = StorageException(
        StorageErrorKind.NAME_CONFLICT,
        "Something with that name is already there.",
    )

    /**
     * The live session, opening it on first use. Opening holds the lock, so
     * two callers arriving together share the one sign-in instead of racing
     * two; a session that has closed is forgotten rather than reused.
     */
    private fun link(): Link {
        var stale: Detached? = null
        try {
            return synchronized(connectionLock) {
                val cached = sftp
                if (cached != null && cached.isOpen && session?.isOpen == true) {
                    return@synchronized Link(cached, serial)
                }
                if (cached != null || session != null || client != null) {
                    stale = detachLocked()
                }
                val mine = ++nextSerial
                openingSerial = mine
                try {
                    openConnection(mine)
                } finally {
                    openingSerial = 0L
                }
                Link(sftp!!, mine)
            }
        } finally {
            stale?.close(immediately = true)
        }
    }

    /** Forgets a connection that died, so the next call opens a fresh one. */
    private fun dropIfBroken(error: Throwable, serial: Long) {
        if (SftpErrors.isBrokenConnection(error) || session?.isOpen == false) {
            detach(serial, immediately = true)
        }
    }

    /**
     * Takes the session numbered [expected] out of the fields and closes it
     * outside the lock, or does nothing when a newer session has taken its
     * place. A null [expected] closes whatever is there.
     */
    private fun detach(expected: Long?, immediately: Boolean): Boolean {
        val detached = synchronized(connectionLock) {
            if (expected != null && serial != expected) return false
            detachLocked()
        } ?: return false
        detached.close(immediately)
        return true
    }

    /** The fields, emptied. The caller holds [connectionLock]. */
    private fun detachLocked(): Detached? {
        val detached = Detached(sftp, session, client)
        sftp = null
        session = null
        client = null
        serial = 0L
        // A new connection may be a different account, so where its home is has
        // to be asked again rather than remembered.
        home = null
        homeWasGuessed = false
        return if (detached.sftp == null && detached.session == null && detached.client == null) {
            null
        } else {
            detached
        }
    }

    /**
     * Opens the connection, checking the host key before any secret is used.
     *
     * The order matters: the key is verified while the session is being set up, so a
     * server that is not the one expected never receives the password at all. A key
     * that cannot even be read is found out before dialling, so it costs no login
     * attempt and pins no host key.
     */
    private fun openConnection(mine: Long): SftpClient {
        // Before anything from the library is touched - reading a key pair loads it just as
        // surely as dialling does - the process has to have been given a home directory.
        SshProcess.ensurePrepared()
        if (!credentials.usable) {
            throw StorageException(
                StorageErrorKind.NOT_SUPPORTED,
                "This server has nothing kept to sign in with.",
            )
        }
        val keyPairs = credentials.keyText?.let { text ->
            val pairs = try {
                readKeyPairs(text, credentials.keyPassphrase)
            } catch (error: Throwable) {
                throw StorageException(
                    StorageErrorKind.UNKNOWN,
                    "The kept key could not be read. If it has a passphrase, the " +
                        "passphrase may be wrong.",
                    error,
                )
            }
            if (pairs.isEmpty()) {
                throw StorageException(
                    StorageErrorKind.UNKNOWN,
                    "The kept key could not be read. If it has a passphrase, the " +
                        "passphrase may be wrong.",
                )
            }
            pairs
        }

        // A changed key is remembered here and reported as itself after the
        // connection fails, instead of being thrown through the library -
        // which wraps it, retries it, and renames it "could not be reached".
        val changedKey = AtomicReference<HostKeyChangedException?>(null)
        val trustFailure = AtomicReference<Throwable?>(null)
        // Setting the default client up loads the library's own classes, so it is inside
        // the guard with everything else: whatever it throws is a sentence on the screen,
        // not the end of the process.
        val sshClient = try {
            SshClient.setUpDefaultClient()
        } catch (error: Throwable) {
            throw StorageException(
                StorageErrorKind.UNKNOWN,
                "The SSH library could not start on this phone.",
                error,
            )
        }
        sshClient.serverKeyVerifier =
            org.apache.sshd.client.keyverifier.ServerKeyVerifier { _, _, key ->
                verifyHostKey(key, changedKey, trustFailure)
            }
        // A heartbeat keeps a quiet session warm through NATs and notices a
        // dead one; the idle limit is only a long backstop behind it.
        org.apache.sshd.core.CoreModuleProperties.HEARTBEAT_INTERVAL.set(
            sshClient,
            java.time.Duration.ofMillis(SftpTimeouts.HEARTBEAT_MILLIS),
        )
        org.apache.sshd.core.CoreModuleProperties.HEARTBEAT_NO_REPLY_MAX.set(
            sshClient,
            SftpTimeouts.HEARTBEAT_NO_REPLY_MAX,
        )
        org.apache.sshd.core.CoreModuleProperties.IDLE_TIMEOUT.set(
            sshClient,
            java.time.Duration.ofMillis(SftpTimeouts.IDLE_MILLIS),
        )

        val newSession = try {
            // Starting the client loads the library's own machinery, so it is inside the
            // guard too: a failure here is the server being unreachable in the app's terms,
            // not something that should take the app down with it.
            sshClient.start()
            connectWithOneRetry(sshClient, changedKey)
        } catch (error: Throwable) {
            runCatching { sshClient.stop() }
            changedKey.get()?.let { throw it }
            trustFailure.get()?.let { failure ->
                throw StorageException(
                    StorageErrorKind.UNKNOWN,
                    "The server's key could not be saved, so the connection was stopped.",
                    failure,
                )
            }
            throw SftpErrors.unreachable(error)
        }

        try {
            keyPairs?.forEach { newSession.addPublicKeyIdentity(it) }
            credentials.password?.let { newSession.addPasswordIdentity(it) }
            newSession.auth().verify(SftpTimeouts.AUTH_MILLIS)
        } catch (error: Throwable) {
            runCatching { newSession.close(true) }
            runCatching { sshClient.stop() }
            throw SftpErrors.map(error)
        }

        // The SFTP channel is part of opening: a server that signs in but
        // refuses the subsystem has not opened, and leaving the session
        // behind would leak it on every attempt.
        val channel = try {
            SftpClientFactory.instance().createSftpClient(newSession)
        } catch (error: Throwable) {
            runCatching { newSession.close(true) }
            runCatching { sshClient.stop() }
            throw SftpErrors.map(error)
        }

        client = sshClient
        session = newSession
        sftp = channel
        serial = mine
        // Only a sign-in that reached a working SFTP channel dates the connection.
        runCatching { onOpened?.invoke() }
        return channel
    }

    /**
     * Decides about the key a server offered, during key exchange, before any
     * secret is offered. Returning false stops the connection; the reason is
     * kept aside so it can be reported as itself.
     *
     * A server with a certificate is asked about twice - its authority's key,
     * then its own - so a refusal on the first question is only a candidate
     * until the second is answered: either key matching the remembered one
     * is the server that was trusted.
     */
    private fun verifyHostKey(
        key: java.security.PublicKey,
        changedKey: AtomicReference<HostKeyChangedException?>,
        trustFailure: AtomicReference<Throwable?>,
    ): Boolean {
        // The SSH wire encoding, so the fingerprint is the one ssh-keygen
        // prints. Older builds hashed the Java encoding instead; a remembered
        // fingerprint in that spelling still proves the same key, and is
        // brought up to date rather than reported as a changed key.
        val fingerprint = org.apache.sshd.common.config.keys.KeyUtils.getFingerPrint(key)
            ?.takeIf { it.startsWith("SHA256:") }
            ?: key.encoded?.let { SftpFingerprints.of(it) }
            ?: return false
        val remembered = trust.remembered()
        return when (SftpHostKeys.decide(remembered, fingerprint)) {
            HostKeyDecision.MATCH -> {
                changedKey.set(null)
                true
            }
            HostKeyDecision.FIRST_TIME ->
                pinHostKey(fingerprint, replacing = null, changedKey, trustFailure)
            HostKeyDecision.CHANGED -> {
                val legacy = key.encoded?.let { SftpFingerprints.of(it) }
                if (remembered != null && legacy != null &&
                    SftpFingerprints.same(remembered, legacy)
                ) {
                    pinHostKey(fingerprint, replacing = remembered, changedKey, trustFailure)
                } else {
                    changedKey.set(
                        HostKeyChangedException(
                            remembered = remembered.orEmpty(),
                            current = fingerprint,
                        ),
                    )
                    false
                }
            }
        }
    }

    /** Writes a first-seen (or re-spelled) fingerprint down, and checks it stuck. */
    private fun pinHostKey(
        fingerprint: String,
        replacing: String?,
        changedKey: AtomicReference<HostKeyChangedException?>,
        trustFailure: AtomicReference<Throwable?>,
    ): Boolean {
        val pinned = try {
            trust.accept(fingerprint, replacing)
        } catch (error: Throwable) {
            trustFailure.set(error)
            return false
        }
        if (pinned) {
            changedKey.set(null)
            return true
        }
        // Another connection pinned a key first. The same key is fine; a
        // different one is exactly the change pinning exists to catch.
        val now = trust.remembered()
        if (now != null && SftpFingerprints.same(now, fingerprint)) {
            changedKey.set(null)
            return true
        }
        changedKey.set(
            HostKeyChangedException(remembered = now.orEmpty(), current = fingerprint),
        )
        return false
    }

    /**
     * Opens the connection, trying once more if it never opened at all.
     *
     * A retry here is only for a line that failed: the password and the key
     * are offered after this, so a retry can never be a second failed login,
     * and a changed host key or a name that does not exist is never retried.
     */
    private fun connectWithOneRetry(
        sshClient: SshClient,
        changedKey: AtomicReference<HostKeyChangedException?>,
    ): ClientSession {
        var attempt = 1
        while (true) {
            try {
                return sshClient.connect(user, host, port)
                    .verify(SftpTimeouts.CONNECT_MILLIS)
                    .session
            } catch (error: Exception) {
                if (changedKey.get() != null ||
                    !SftpTimeouts.worthAnotherTry(attempt, error)
                ) {
                    throw error
                }
                try {
                    Thread.sleep(SftpTimeouts.delayBefore(attempt))
                } catch (interrupted: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw error
                }
                attempt++
            }
        }
    }

    /**
     * Reads a private key out of the text the user imported, using the passphrase
     * when the key carries one. The aggregate reader takes every form the import
     * accepts - OpenSSH, traditional PEM and PKCS#8. Nothing here writes the key
     * or the passphrase anywhere: both stay in memory for the connection.
     */
    private fun readKeyPairs(
        keyText: String,
        passphrase: String?,
    ): Collection<java.security.KeyPair> =
        org.apache.sshd.common.util.security.SecurityUtils.getKeyPairResourceParser()
            .loadKeyPairs(
                null,
                null,
                org.apache.sshd.common.config.keys.FilePasswordProvider { _, _, _ ->
                    passphrase.orEmpty()
                },
                java.io.StringReader(keyText),
            ) ?: emptyList()

    /**
     * Closes the connection without making the caller wait for it.
     *
     * A screen going away calls this, and a screen goes away on the drawing thread. On a
     * server that is not answering, closing the session can sit there for seconds: on that
     * thread it is the app freezing. The close names the session it belongs to, so a
     * connection opened after it - the same server opened again - is never the one
     * it tears down.
     */
    override fun close() {
        val target = openingSerial.takeIf { it != 0L } ?: serial
        if (target == 0L) return
        closeScope.launch { detach(target, immediately = false) }
    }

    /** Closes here and now. The tests use it, and so does a call that found the link dead. */
    internal fun closeNow() {
        detach(null, immediately = true)
    }

    /**
     * A download stream whose failures are said in the app's own terms, like
     * every other failure, instead of reaching the caller as a raw library
     * exception. Closing twice is harmless.
     */
    private inner class MappedInputStream(
        delegate: InputStream,
        private val serial: Long,
    ) : FilterInputStream(delegate) {
        private val closed = AtomicBoolean(false)

        override fun read(): Int = mapped { super.read() }
        override fun read(bytes: ByteArray, offset: Int, length: Int): Int =
            mapped { super.read(bytes, offset, length) }
        override fun skip(count: Long): Long = mapped { super.skip(count) }
        override fun available(): Int = mapped { super.available() }

        override fun close() {
            if (!closed.compareAndSet(false, true)) return
            mapped { super.close() }
        }

        private fun <T> mapped(block: () -> T): T = try {
            block()
        } catch (error: IOException) {
            dropIfBroken(error, serial)
            throw SftpErrors.map(error)
        }
    }

    /** An upload stream, with the same plain failures as [MappedInputStream]. */
    private inner class MappedOutputStream(
        delegate: OutputStream,
        private val serial: Long,
    ) : FilterOutputStream(delegate) {
        private val closed = AtomicBoolean(false)

        override fun write(byte: Int) = mapped { super.write(byte) }
        override fun write(bytes: ByteArray, offset: Int, length: Int) =
            mapped { super.write(bytes, offset, length) }
        override fun flush() = mapped { super.flush() }

        override fun close() {
            if (!closed.compareAndSet(false, true)) return
            mapped { super.close() }
        }

        private fun <T> mapped(block: () -> T): T = try {
            block()
        } catch (error: IOException) {
            dropIfBroken(error, serial)
            throw SftpErrors.map(error)
        }
    }

    companion object {
        const val PROVIDER_ID = "sftp"

        /** How many entries are handed on at a time while a folder is being read. */
        private const val BATCH_SIZE = 200

        /** How often the watchdog looks at a request that is still running. */
        private const val WATCHDOG_STEP_MILLIS = 1_000L
    }
}
