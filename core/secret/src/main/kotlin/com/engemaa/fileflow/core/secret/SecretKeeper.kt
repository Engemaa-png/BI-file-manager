package com.engemaa.fileflow.core.secret

import java.io.InputStream

/** Where the hidden folders are kept: the list, and the bytes. */
interface SecretIndex {
    fun all(): List<SecretFolder>

    fun add(folder: SecretFolder)

    fun remove(id: String)
}

interface SecretPayloads {

    /** Writes one file of a hidden folder, at its path inside that folder. */
    fun write(id: String, path: String, input: InputStream): Long

    /** Reads one back, for putting it where it belongs again. */
    fun read(id: String, path: String): InputStream

    /** Everything a hidden folder holds, by path. */
    fun contents(id: String): List<SecretFile>

    /** Drops one file, once it is back out on the device and must not go out twice. */
    fun drop(id: String, path: String)

    /** Drops a hidden folder's bytes, once they are back out or it is deleted. */
    fun clear(id: String)
}

/**
 * Hiding a folder, opening it again, and taking it back out.
 *
 * The three things the feature is: the files are copied into the app's own storage and the
 * folder they came from is then removed by the caller, the passphrase is checked against a
 * salted hash, and revealing writes every file back to the path it came from. Nothing here
 * encrypts anything, which is why the screens call it hidden and never secure.
 */
class SecretKeeper(
    private val index: SecretIndex,
    private val payloads: SecretPayloads,
) {

    fun folders(): List<SecretFolder> = index.all().sortedByDescending { it.hiddenAt }

    fun folder(id: String): SecretFolder? = index.all().firstOrNull { it.id == id }

    /** The folder that used to be at [path], for a gesture made there. */
    fun atPath(path: String): SecretFolder? =
        index.all().firstOrNull { it.originalPath.trimEnd('/') == path.trimEnd('/') }

    /**
     * The hidden child of the folder at [parentPath] that answers to [gesture].
     *
     * The gesture is made in the folder the hidden one lived in, because that is the folder
     * still on the device: the hidden one is not there to gesture in. Each child records the
     * gesture that opens it, so one parent holds several children: one on a scroll to the
     * top, one on a scroll to the bottom, and the rest on a file in the parent that he
     * names.
     */
    fun atParent(
        parentPath: String,
        gesture: SecretGesture,
        tappedFile: String? = null,
    ): SecretFolder? {
        val parent = parentPath.trimEnd('/')
        return index.all()
            .filter { folder ->
                parentOf(folder.originalPath) == parent &&
                    SecretGestureRules.opens(folder, gesture, tappedFile)
            }
            .maxByOrNull { it.hiddenAt }
    }

    private fun parentOf(path: String): String {
        val clean = path.trimEnd('/')
        val cut = clean.lastIndexOf('/')
        return if (cut <= 0) clean else clean.substring(0, cut)
    }

    /**
     * Hides one folder: [files] is what it holds, by path relative to its top, and each
     * read hands back that file's bytes.
     */
    fun hide(
        name: String,
        originalPath: String,
        originalName: String,
        passphrase: String,
        gesture: SecretGesture,
        tapFileName: String?,
        files: List<SecretFile>,
        open: (SecretFile) -> InputStream,
        now: Long = System.currentTimeMillis(),
    ): SecretFolder? {
        if (!SecretPassphrase.acceptable(passphrase)) return null
        if (files.isEmpty()) return null
        // One gesture opens one child in a folder: a second child on the same gesture would
        // make the first unreachable, so the caller is told rather than given a folder that
        // nothing can open.
        if (atParent(parentOf(originalPath), gesture, tapFileName) != null) return null
        val salt = SecretPassphrase.newSalt()
        val id = newId()
        var bytes = 0L
        files.forEach { file ->
            bytes += payloads.write(id, file.path, open(file))
        }
        val folder = SecretFolder(
            id = id,
            name = name.ifBlank { originalName },
            originalPath = originalPath,
            originalName = originalName,
            passphraseHash = SecretPassphrase.hash(passphrase, salt),
            salt = salt,
            gesture = gesture,
            tapFileName = tapFileName,
            files = files.size,
            bytes = bytes,
            hiddenAt = now,
        )
        index.add(folder)
        return folder
    }

    /** Whether [passphrase] opens it. */
    fun opens(id: String, passphrase: String): Boolean {
        val folder = folder(id) ?: return false
        return SecretPassphrase.matches(folder, passphrase)
    }

    fun contents(id: String): List<SecretFile> = payloads.contents(id)

    /** One file's bytes, for a caller that writes them out where they belong. */
    fun read(id: String, path: String): InputStream = payloads.read(id, path)

    /**
     * Writes every file of a hidden folder back out, and forgets it.
     *
     * [write] is given the path the file should have on the device and its bytes. It returns
     * how many files went back, so a reveal that failed halfway says so instead of claiming
     * the folder is out.
     */
    fun reveal(id: String, write: (path: String, input: InputStream) -> Boolean): Int {
        val folder = folder(id) ?: return 0
        var done = 0
        contents(id).forEach { file ->
            val full = folder.originalPath.trimEnd('/') + "/" + file.path
            val wrote = try {
                payloads.read(id, file.path).use { input -> write(full, input) }
            } catch (error: Exception) {
                false
            }
            if (wrote) done++
        }
        if (done == contents(id).size) {
            payloads.clear(id)
            index.remove(id)
        }
        return done
    }

    /**
     * The files he picked to take out of a hidden folder, and where each one goes.
     *
     * Taking files out is two steps because the caller's way of writing a file may be
     * asynchronous: this says what to write and where, and [tookOut] is told what landed.
     * Nothing changes in the hidden folder until [tookOut] is called.
     */
    fun takeOut(id: String, paths: List<String>): List<SecretOut> {
        val folder = folder(id) ?: return emptyList()
        return contents(id)
            .filter { it.path in paths }
            .map { file ->
                SecretOut(
                    id = id,
                    path = file.path,
                    destination = folder.originalPath.trimEnd('/') + "/" + file.path,
                    size = file.size,
                )
            }
    }

    /** One file on its way out of a hidden folder. */
    data class SecretOut(
        val id: String,
        /** Where it sits inside the hidden folder. */
        val path: String,
        /** The path it goes back to on the device. */
        val destination: String,
        val size: Long,
    )

    /**
     * Records what actually came out: those files are dropped from the hidden copy, so a
     * later take-out cannot write them a second time. What stayed behind stays hidden, and a
     * folder with nothing left in it is forgotten.
     */
    fun tookOut(id: String, landed: List<String>) {
        val folder = folder(id) ?: return
        landed.forEach { path -> payloads.drop(id, path) }
        val left = contents(id)
        if (left.isEmpty()) {
            payloads.clear(id)
            index.remove(id)
        } else {
            index.add(folder.copy(files = left.size, bytes = left.sumOf { it.size }))
        }
    }

    /** One file's bytes, for a caller taking it out of a hidden folder. */
    fun bytes(id: String, path: String): InputStream = payloads.read(id, path)

    /** Forgets a hidden folder and its bytes, when he says so. */
    fun forget(id: String): Boolean {
        payloads.clear(id)
        index.remove(id)
        return true
    }

    private fun newId(): String =
        "secret-" + java.util.UUID.randomUUID().toString().take(8)
}
