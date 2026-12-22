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

    /**
     * The fingerprint in the form SSH clients print: SHA256: followed by base64,
     * over the key's SSH wire encoding. The provider hands that encoding in, so
     * the value shown here is the one `ssh-keygen -lf` prints for the same key
     * and the two can be compared out of band.
     */
    fun of(publicKeyBlob: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBlob)
        val base64 = Base64.getEncoder().encodeToString(digest).trimEnd('=')
        return "SHA256:" + base64
    }

    /** Whether two fingerprints name the same key, allowing for padding and case of the prefix. */
    fun same(one: String, other: String): Boolean =
        normalise(one) == normalise(other)

    private fun normalise(fingerprint: String): String {
        val compact = fingerprint.filterNot { it.isWhitespace() }.trimEnd('=')
        // The base64 body is case-sensitive; only the "SHA256:" prefix is not.
        return if (compact.length > PREFIX.length &&
            compact.substring(0, PREFIX.length).equals(PREFIX, ignoreCase = true)
        ) {
            PREFIX + compact.substring(PREFIX.length)
        } else {
            compact
        }
    }

    private const val PREFIX = "SHA256:"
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
}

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

    /**
     * The server path a typed or saved path means, with "." and ".." settled.
     *
     * This is the one place typed text is forgiven: surrounding spaces are dropped,
     * backslashes are read as separators, and "~" means the home, because that is
     * how a person writes a server path. Paths that came from the server itself
     * never pass through here, so a real file whose name holds a backslash or a
     * leading space keeps its name.
     */
    fun resolve(home: String, typed: String): String {
        val base = SftpPaths.normalise(home)
        val raw = typed.trim().replace('\\', '/')
        if (raw.isEmpty() || raw == "~") return base
        val fromHome = when {
            raw.startsWith("~/") -> raw.removePrefix("~/")
            raw.startsWith("/") -> return SftpPaths.normalise(raw)
            else -> raw
        }
        return SftpPaths.normalise(
            if (base == SftpPaths.ROOT) "/$fromHome" else "$base/$fromHome",
        )
    }

    fun serverPath(home: String, id: String): String {
        // normalise settles "." and ".." clamped at the browser root, so an id
        // can never address anything above the home it is relative to.
        val clean = SftpPaths.normalise(id)
        val base = SftpPaths.normalise(home)
        if (clean == SftpPaths.ROOT) return base
        return if (base == SftpPaths.ROOT) clean else base + clean
    }
}

/** Remote paths, which always use a forward slash and start at the root. */
object SftpPaths {

    const val ROOT = "/"

    /**
     * Whether [name] can be one entry inside a folder: a single segment, exactly
     * as written. Spaces and backslashes are legal in a server file name and are
     * kept; a slash, "." or ".." would address a different place, so they are not
     * names at all.
     */
    fun isValidName(name: String): Boolean =
        name.isNotEmpty() && name != "." && name != ".." && '/' !in name && '\u0000' !in name

    /**
     * The id of [name] inside [parent]. The name is kept byte for byte: trimming
     * it or rewriting its backslashes would point at a different file than the
     * one the server listed.
     */
    fun join(parent: String, name: String): String {
        require(isValidName(name)) { "Not a single file name: $name" }
        val base = normalise(parent)
        return if (base == ROOT) ROOT + name else base + "/" + name
    }

    /**
     * One spelling for a path: a leading slash, no repeated slashes, no trailing
     * slash, and "." / ".." settled without ever climbing above the root.
     * Nothing else is touched - a segment's spaces and backslashes are part of
     * the name the server gave it.
     */
    fun normalise(path: String): String {
        val settled = mutableListOf<String>()
        path.split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> if (settled.isNotEmpty()) settled.removeAt(settled.size - 1)
                else -> settled.add(part)
            }
        }
        return if (settled.isEmpty()) ROOT else "/" + settled.joinToString("/")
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
