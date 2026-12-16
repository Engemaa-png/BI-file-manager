package com.engemaa.fileflow.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.engemaa.fileflow.app.sftp.SftpKeys
import android.provider.OpenableColumns
import android.app.Activity
import com.engemaa.fileflow.app.sftp.HostKeyTrust
import com.engemaa.fileflow.app.sftp.PassphraseNeed
import com.engemaa.fileflow.feature.browser.ListingAge
import com.engemaa.fileflow.app.sftp.SftpCredentials
import com.engemaa.fileflow.app.sftp.SftpErrors
import com.engemaa.fileflow.app.sftp.SftpPaths
import com.engemaa.fileflow.app.sftp.SftpStorageProvider
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding

/**
 * The SFTP connections: a list, an editor, and nothing that pretends to be more.
 *
 * The screen is marked so Android refuses screenshots of it while it is open, and
 * the password field is masked. What is stored is said in one line above the list,
 * because "where does my password go" is the first question anyone should ask of a
 * screen like this.
 *
 * "Check the server" is deliberately not called "Test connection": it opens a TCP
 * connection and reads the SSH banner, which says the server is reachable and speaks
 * SSH. It does not test the password; "Test the login" on a saved server does that, and
 * a button that claims more than it did is worse than no button.
 */
@Composable
internal fun SftpSection(
    store: SftpConnectionStore,
    onBrowse: (SftpConnection) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var connections by remember { mutableStateOf(store.all()) }
    var editing by remember { mutableStateOf<SftpConnection?>(null) }
    var deleting by remember { mutableStateOf<SftpConnection?>(null) }
    var confirmingForget by remember { mutableStateOf(false) }
    var check by remember { mutableStateOf<ServerCheck?>(null) }
    var checking by remember { mutableStateOf(false) }
    // One test at a time, named by the connection it is running for, so a result
    // is never shown under the wrong server.
    var testing by remember { mutableStateOf<String?>(null) }
    var testResult by remember { mutableStateOf<Pair<String, LoginTest>?>(null) }

    KeepScreenPrivate()

    // The same rule as every other Settings section: Settings scrolls, this does
    // not. Two scrolls in one direction would be measured with an unbounded height
    // and throw.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "The password is kept sealed with a key that only this phone holds. " +
                "It is not in a backup, not on a server, and it cannot be read off the " +
                "device's files; a new phone means typing it once.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        connections.forEach { connection ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(connection.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = connection.user + "@" + connection.host + ":" + connection.port,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = connection.lastUsedAt?.let { used ->
                            "Last opened " + ListingAge.of(used, System.currentTimeMillis())
                        } ?: "Never opened",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = when {
                            connection.auth == SftpAuth.KEY && store.hasKey(connection.id) ->
                                "A key is kept for it" +
                                    if (store.hasKeyPassphrase(connection.id)) {
                                        ", with its passphrase."
                                    } else {
                                        "."
                                    }
                            connection.auth == SftpAuth.KEY -> "No key is kept for it yet."
                            store.hasPassword(connection.id) -> "A password is kept for it."
                            else -> "No password is kept for it."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onBrowse(connection) },
                            enabled = if (connection.auth == SftpAuth.KEY) {
                                store.hasKey(connection.id)
                            } else {
                                store.hasPassword(connection.id)
                            },
                        ) { Text("Open") }
                        OutlinedButton(onClick = { editing = connection }) { Text("Change") }
                        OutlinedButton(
                            onClick = {
                                val credentials = if (connection.auth == SftpAuth.KEY) {
                                    SftpCredentials(
                                        keyText = store.keyText(connection.id),
                                        keyPassphrase = store.keyPassphrase(connection.id),
                                    )
                                } else {
                                    SftpCredentials(password = store.password(connection.id))
                                }
                                if (!credentials.usable) {
                                    testResult = connection.id to LoginTest(
                                        false,
                                        if (connection.auth == SftpAuth.KEY) {
                                            "There is no key kept for this server, so there is " +
                                                "nothing to sign in with."
                                        } else {
                                            "There is no password kept for this server, so there " +
                                                "is nothing to sign in with."
                                        },
                                    )
                                    return@OutlinedButton
                                }
                                testing = connection.id
                                testResult = null
                                scope.launch {
                                    val result = testLogin(
                                        connection = connection,
                                        credentials = credentials,
                                        remembered = { store.find(connection.id)?.fingerprint },
                                        acceptKey = { fingerprint ->
                                            store.rememberFingerprint(connection.id, fingerprint)
                                        },
                                    )
                                    testResult = connection.id to result
                                    testing = null
                                    if (result.signedIn) store.markUsed(connection.id)
                                    connections = store.all()
                                }
                            },
                            enabled = testing == null,
                        ) {
                            Text(
                                if (testing == connection.id) "Testing…" else "Test the login",
                            )
                        }
                        TextButton(onClick = { deleting = connection }) { Text("Delete") }
                    }
                    testResult?.takeIf { it.first == connection.id }?.let { (_, result) ->
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (result.signedIn) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                    }
                }
            }
        }

        if (connections.isEmpty()) {
            Text(
                "No servers yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Button(onClick = { editing = newConnection() }) { Text("Add a server") }
        if (connections.isNotEmpty()) {
            TextButton(onClick = { confirmingForget = true }) { Text("Forget everything") }
        }

        Text(
            text = "Test the login signs in with the kept password and reads the top folder, " +
                "so it proves the address, the server's key and the password together. It " +
                "does not touch any file.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    editing?.let { connection ->
        SftpEditor(
            connection = connection,
            existing = store.find(connection.id) != null,
            checking = checking,
            check = check,
            onCheck = { draft ->
                checking = true
                scope.launch {
                    check = checkServer(draft.host, draft.port)
                    checking = false
                }
            },
            hasKeptKey = store.hasKey(connection.id),
            onSave = { saved, password, keyText, keyPassphrase ->
                store.save(saved, password)
                if (keyText != null) {
                    store.saveKey(saved.id, keyText, keyPassphrase)
                    val updated = store.find(saved.id)
                    if (updated != null) {
                        store.save(updated.copy(keyHasPassphrase = !keyPassphrase.isNullOrEmpty()))
                    }
                }
                connections = store.all()
                editing = null
                check = null
            },
            onDismiss = {
                editing = null
                check = null
            },
        )
    }

    deleting?.let { connection ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this server?") },
            text = {
                Text(
                    "The connection and its kept password both go. Nothing on the server " +
                        "is touched.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        store.delete(connection.id)
                        connections = store.all()
                        deleting = null
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Keep") }
            },
        )
    }

    if (confirmingForget) {
        AlertDialog(
            onDismissRequest = { confirmingForget = false },
            title = { Text("Forget every server and password?") },
            text = {
                Text(
                    "All connections and every kept password go, and the key that sealed " +
                        "them is destroyed with them, so nothing that was sealed can be read " +
                        "again even from a copy.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        store.forgetEverything()
                        connections = store.all()
                        confirmingForget = false
                    },
                ) { Text("Forget everything") }
            },
            dismissButton = {
                TextButton(onClick = { confirmingForget = false }) { Text("Cancel") }
            },
        )
    }
}

private fun newConnection() = SftpConnection(
    id = UUID.randomUUID().toString(),
    name = "",
    host = "",
    port = 22,
    user = "",
)

/** The editor for one connection. The password is never shown back. */
@Composable
private fun SftpEditor(
    connection: SftpConnection,
    existing: Boolean,
    checking: Boolean,
    check: ServerCheck?,
    onCheck: (SftpConnection) -> Unit,
    hasKeptKey: Boolean,
    onSave: (SftpConnection, String?, String?, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(connection) }
    var password by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf(connection.port.toString()) }
    var keyText by remember { mutableStateOf("") }
    var keyLabel by remember { mutableStateOf(connection.keyLabel.orEmpty()) }
    var keyPassphrase by remember { mutableStateOf("") }
    var keyProblem by remember { mutableStateOf<String?>(null) }
    var keyHint by remember { mutableStateOf<String?>(null) }
    var readingKey by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val keyReady = draft.auth == SftpAuth.PASSWORD ||
        keyText.isNotEmpty() || hasKeptKey
    val usable = draft.name.isNotBlank() && draft.host.isNotBlank() && draft.user.isNotBlank() &&
        (draft.port in 1..65535) && keyReady

    // The system picker is the only way in: the app never browses for a key itself.
    val keyPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        readingKey = true
        scope.launch {
            val read = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().toString(Charsets.UTF_8)
                    }
                }
            }.getOrNull()
            readingKey = false
            val text = read?.trim().orEmpty()
            if (!SftpKeys.looksLikePrivateKey(text)) {
                keyProblem = "That file does not look like an OpenSSH private key."
                keyText = ""
                return@launch
            }
            keyProblem = null
            keyText = text
            keyLabel = SftpKeys.labelFor(displayNameOf(context, uri), text)
            // What the file itself says about a passphrase, said as what it is:
            // a statement about the file, not a guess about whether one is needed.
            keyHint = when (SftpKeys.passphraseNeed(text)) {
                PassphraseNeed.REQUIRED -> "This key says it is encrypted, so its passphrase is needed."
                PassphraseNeed.UNKNOWN ->
                    "This key does not say whether it has a passphrase. Type one if it does."
                PassphraseNeed.NONE -> "This key says it has no passphrase."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing) "Change the server" else "Add a server") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { draft = draft.copy(name = it) },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.host,
                    onValueChange = { draft = draft.copy(host = it.trim()) },
                    label = { Text("Host") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { text ->
                            portText = text.filter { it.isDigit() }.take(5)
                            draft = draft.copy(port = portText.toIntOrNull() ?: 0)
                        },
                        label = { Text("Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(0.4f),
                    )
                    OutlinedTextField(
                        value = draft.user,
                        onValueChange = { draft = draft.copy(user = it) },
                        label = { Text("User") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = draft.startPath,
                    onValueChange = { draft = draft.copy(startPath = it.trim()) },
                    label = { Text("Folder to open") },
                    placeholder = { Text("/home/user/files") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Leave it empty to open the server's top folder. The path is the " +
                        "folder on the server, written the way the server writes it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Sign in with",
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val passwordChosen = draft.auth == SftpAuth.PASSWORD
                    if (passwordChosen) {
                        Button(onClick = {}) { Text("Password") }
                    } else {
                        OutlinedButton(
                            onClick = { draft = draft.copy(auth = SftpAuth.PASSWORD) },
                        ) { Text("Password") }
                    }
                    if (passwordChosen) {
                        OutlinedButton(
                            onClick = { draft = draft.copy(auth = SftpAuth.KEY) },
                        ) { Text("Key file") }
                    } else {
                        Button(onClick = {}) { Text("Key file") }
                    }
                }
                if (draft.auth == SftpAuth.PASSWORD) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = {
                            Text(
                                if (existing) {
                                    "Password (leave empty to keep the one kept)"
                                } else {
                                    "Password"
                                },
                            )
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { keyPicker.launch(arrayOf("*/*")) },
                            enabled = !readingKey,
                        ) {
                            Text(
                                when {
                                    readingKey -> "Reading the file…"
                                    keyText.isNotEmpty() -> "Choose another key"
                                    else -> "Choose a key file"
                                },
                            )
                        }
                        Text(
                            text = when {
                                keyLabel.isNotEmpty() -> " " + keyLabel
                                hasKeptKey -> " A key is kept for this server."
                                else -> " No key yet."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    keyProblem?.let { problem ->
                        Text(
                            text = problem,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    OutlinedTextField(
                        value = keyPassphrase,
                        onValueChange = { keyPassphrase = it },
                        label = { Text("Key passphrase, if it has one") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    keyHint?.let { hint ->
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "An OpenSSH key file is read only through the system picker. It is " +
                            "sealed with the same key as a password, and a passphrase is kept " +
                            "as a second sealed secret.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { onCheck(draft) },
                        enabled = usable && !checking,
                    ) { Text(if (checking) "Checking…" else "Check the server") }
                    Text(
                        " Opens a connection and reads what it answers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                check?.let { result ->
                    Text(
                        text = result.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (result.reachable) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        draft,
                        password.takeIf { it.isNotEmpty() && draft.auth == SftpAuth.PASSWORD },
                        keyText.takeIf { it.isNotEmpty() },
                        keyPassphrase.takeIf { it.isNotEmpty() },
                    )
                },
                enabled = usable,
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/** What a login test found, in words rather than an exception. */
internal data class LoginTest(val signedIn: Boolean, val message: String)

/**
 * Signs in with the kept password and reads the top folder.
 *
 * That is what it proves: the address, the server's key and the password, all
 * together, and that the account may list a folder. It does not prove the account
 * can write, and it does not touch a file to find out.
 */
internal suspend fun testLogin(
    connection: SftpConnection,
    credentials: SftpCredentials,
    remembered: () -> String?,
    acceptKey: (String) -> Unit,
): LoginTest = withContext(Dispatchers.IO) {
    val provider = SftpStorageProvider(
        host = connection.host,
        port = connection.port,
        user = connection.user,
        credentials = credentials,
        trust = object : HostKeyTrust {
            override fun remembered(): String? = remembered()
            override fun accept(fingerprint: String) = acceptKey(fingerprint)
        },
    )
    try {
        val entries = provider.list(SftpPaths.ROOT)
        val said = when (entries.size) {
            0 -> "Signed in, and the top folder is empty."
            1 -> "Signed in, and the top folder holds 1 item."
            else -> "Signed in, and the top folder holds " + entries.size + " items."
        }
        LoginTest(true, said)
    } catch (error: Exception) {
        val mapped = SftpErrors.map(error)
        LoginTest(false, "The test did not get in. " + mapped.message)
    } finally {
        provider.close()
    }
}

/** What the reachability check found, in words rather than an exception. */
internal data class ServerCheck(val reachable: Boolean, val message: String)

/**
 * Opens a TCP connection and reads the SSH banner.
 *
 * That is all it proves: the address answers, something speaks SSH there, and which
 * SSH it says it is. It does not prove the user or the password, and it says so.
 */
internal suspend fun checkServer(host: String, port: Int): ServerCheck = withContext(Dispatchers.IO) {
    if (host.isBlank() || port !in 1..65535) {
        return@withContext ServerCheck(false, "That address is not complete yet.")
    }
    try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), 8000)
            socket.soTimeout = 8000
            val banner = socket.getInputStream().bufferedReader().readLine().orEmpty()
            if (banner.startsWith("SSH-")) {
                ServerCheck(true, "The server answered: " + banner.trim())
            } else {
                ServerCheck(false, "Something answered, but it did not speak SSH.")
            }
        }
    } catch (error: Exception) {
        ServerCheck(false, "Nothing answered at that address and port.")
    }
}

/**
 * What is shown instead of a connection when the phone has no network.
 *
 * It says the true thing, which is about the phone and not the server, and it
 * offers the one action that can change the answer.
 */
@Composable
internal fun SftpOfflineScreen(name: String, onRetry: () -> Unit, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("This phone is not on a network", style = MaterialTheme.typography.titleMedium)
        Text(
            "There is nothing to reach " + name + " with until it is. Nothing was sent to " +
                "the server and nothing changed on it.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRetry) { Text("Try again") }
            TextButton(onClick = onBack) { Text("Back") }
        }
    }
}

/** Refuses screenshots and the recent-apps thumbnail while this screen is open. */
@Composable
private fun KeepScreenPrivate() {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(activity) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

/**
 * Shown when a server has no password kept: the browser cannot open it, and this
 * says why rather than failing at the connection with a network error.
 */
@Composable
internal fun SftpNoPasswordScreen(name: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Nothing to sign in with for " + name, style = MaterialTheme.typography.titleMedium)
        Text(
            "This server was saved without a password or a key, or the one it had could not " +
                "be opened, so it cannot be opened. Add one in Settings, SFTP servers.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onBack) { Text("Back") }
    }
}

/** What the picked file is called, for naming the kept key after it. */
private fun displayNameOf(context: Context, uri: android.net.Uri): String? = runCatching {
    context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
}.getOrNull()
