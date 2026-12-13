package com.engemaa.fileflow.app

import android.app.Activity
import com.engemaa.fileflow.app.sftp.HostKeyTrust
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
 * SSH. It does not test the password, because the transport that would is not built
 * yet, and a button that claims more than it did is worse than no button.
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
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
                        text = if (store.hasPassword(connection.id)) {
                            "A password is kept for it."
                        } else {
                            "No password is kept for it."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onBrowse(connection) },
                            enabled = store.hasPassword(connection.id),
                        ) { Text("Open") }
                        OutlinedButton(onClick = { editing = connection }) { Text("Change") }
                        OutlinedButton(
                            onClick = {
                                val password = store.password(connection.id)
                                if (password == null) {
                                    testResult = connection.id to LoginTest(
                                        false,
                                        "There is no password kept for this server, so there " +
                                            "is nothing to sign in with.",
                                    )
                                    return@OutlinedButton
                                }
                                testing = connection.id
                                testResult = null
                                scope.launch {
                                    val result = testLogin(
                                        connection = connection,
                                        password = password,
                                        remembered = { store.find(connection.id)?.fingerprint },
                                        acceptKey = { fingerprint ->
                                            store.rememberFingerprint(connection.id, fingerprint)
                                        },
                                    )
                                    testResult = connection.id to result
                                    testing = null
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
            onSave = { saved, password ->
                store.save(saved, password)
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
    onSave: (SftpConnection, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(connection) }
    var password by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf(connection.port.toString()) }

    val usable = draft.name.isNotBlank() && draft.host.isNotBlank() && draft.user.isNotBlank() &&
        (draft.port in 1..65535)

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
                    value = password,
                    onValueChange = { password = it },
                    label = {
                        Text(if (existing) "Password (leave empty to keep the one kept)" else "Password")
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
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
                onClick = { onSave(draft, password.takeIf { it.isNotEmpty() }) },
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
    password: String,
    remembered: () -> String?,
    acceptKey: (String) -> Unit,
): LoginTest = withContext(Dispatchers.IO) {
    val provider = SftpStorageProvider(
        host = connection.host,
        port = connection.port,
        user = connection.user,
        password = password,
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
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("No password for " + name, style = MaterialTheme.typography.titleMedium)
        Text(
            "This server was saved without a password, so it cannot be opened. Add one " +
                "in Settings, SFTP servers.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onBack) { Text("Back") }
    }
}
