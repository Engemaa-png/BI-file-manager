package com.engemaa.fileflow.app.sftp

import java.security.MessageDigest
import java.util.Base64

/**
 * The rules that decide whether a server is the one he connected to before, and
 * how a remote path is built.
 *
 * All of this is pure on purpose: it is the part of an SFTP connection that can be
 * tested without a server, and the part where a mistake is expensive. Trusting the
 * wrong host key is how a machine in the middle reads a password.
 */
object SftpFingerprints {

    /** The fingerprint in the form SSH clients print: SHA256: followed by base64. */
    fun of(publicKeyBlob: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBlob)
        val base64 = Base64.getEncoder().encodeToString(digest).trimEnd('=')
        return "SHA256:" + base64
    }

    /** Whether two fingerprints name the same key, allowing for the padding. */
    fun same(one: String, other: String): Boolean =
        normalise(one) == normalise(other)

    private fun normalise(fingerprint: String): String =
        fingerprint.trim().trimEnd('=')
}

/** What to do about the key a server just offered. */
enum class HostKeyDecision {
    /** No key was remembered for this connection: this is the first time. */
    FIRST_TIME,

    /** The same key as last time. */
    MATCH,

    /** A different key. Never continue: this is what an intercepted connection looks like. */
    CHANGED,
}

object SftpHostKeys {

    fun decide(remembered: String?, current: String): HostKeyDecision = when {
        remembered.isNullOrBlank() -> HostKeyDecision.FIRST_TIME
        SftpFingerprints.same(remembered, current) -> HostKeyDecision.MATCH
        else -> HostKeyDecision.CHANGED
    }

    /** The message shown when a key changed. It refuses; it does not offer a way past. */
    fun refusal(remembered: String, current: String): String =
        "The server presented a different key than the one saved (" +
            SftpFingerprints.normaliseForDisplay(remembered) + " before, " +
            SftpFingerprints.normaliseForDisplay(current) + " now). That is what an " +
            "intercepted connection looks like, so the connection was stopped. If the " +
            "server's key really was changed on purpose, delete the connection and add it " +
            "again."
}

private fun SftpFingerprints.normaliseForDisplay(fingerprint: String): String =
    fingerprint.trim().trimEnd('=')

/** Remote paths, which always use a forward slash and start at the root. */
/**
 * Where a browser id sits on the server.
 *
 * The browser's root is the account's home, because that is where every other SFTP client
 * opens and because a server can refuse - or answer empty - for a "/" the account cannot
 * list. So the app's own "/" means the home, and everything under it is relative to it:
 * going up from the top of the home stops there instead of walking into the server's own
 * folders.
 */
internal object SftpHome {

    /**
     * The browser id a path he typed or saved stands for, or null when it is outside the home.
     *
     * A server's own paths are absolute, and the browser's ids are relative to the account's
     * home, so a path saved in the connection's editor has to be translated before it is used
     * as an id: an absolute path under the home becomes the id of that folder, a path without
     * a leading slash is read from the home, and a path above the home has no id at all -
     * because "up" from the top of the home stays there.
     */
    fun browserId(home: String, typed: String): String? {
        val base = SftpPaths.normalise(home)
        val server = resolve(home, typed)
        if (server == base) return SftpPaths.ROOT
        if (base == SftpPaths.ROOT) return server
        return if (server.startsWith(base + "/")) server.removePrefix(base) else null
    }

    /** The server path a typed or saved path means, with "." and ".." settled. */
    fun resolve(home: String, typed: String): String {
        val base = SftpPaths.normalise(home)
        val raw = typed.trim()
        if (raw.isEmpty()) return base
        val joined = if (raw.startsWith("/")) SftpPaths.normalise(raw) else SftpPaths.join(base, raw)
        val parts = joined.split("/").filter { it.isNotEmpty() }
        val settled = mutableListOf<String>()
        parts.forEach { part ->
            when (part) {
                "." -> Unit
                ".." -> if (settled.isNotEmpty()) settled.removeAt(settled.size - 1)
                else -> settled.add(part)
            }
        }
        return "/" + settled.joinToString("/")
    }

    fun serverPath(home: String, id: String): String {
        val clean = SftpPaths.normalise(id)
        val base = SftpPaths.normalise(home)
        if (clean == SftpPaths.ROOT) return base
        return if (base == SftpPaths.ROOT) clean else base + clean
    }
}

object SftpPaths {

    const val ROOT = "/"

    fun join(parent: String, name: String): String {
        val base = normalise(parent)
        val clean = name.trim().trim('/')
        if (clean.isEmpty()) return base
        return if (base == ROOT) ROOT + clean else base + "/" + clean
    }

    fun normalise(path: String): String {
        var result = path.trim().replace('\\', '/')
        while (result.contains("//")) result = result.replace("//", "/")
        if (result.isEmpty()) return ROOT
        if (!result.startsWith("/")) result = "/" + result
        if (result.length > 1 && result.endsWith("/")) result = result.dropLast(1)
        return result
    }

    fun nameOf(path: String): String {
        val clean = normalise(path)
        return if (clean == ROOT) ROOT else clean.substringAfterLast('/')
    }

    fun parentOf(path: String): String {
        val clean = normalise(path)
        if (clean == ROOT) return ROOT
        val cut = clean.lastIndexOf('/')
        return if (cut <= 0) ROOT else clean.substring(0, cut)
    }
}
