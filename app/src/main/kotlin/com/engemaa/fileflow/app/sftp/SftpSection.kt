package com.engemaa.fileflow.app.sftp

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.engemaa.fileflow.app.sftp.SftpKeys
import android.provider.OpenableColumns
import android.app.Activity
import com.engemaa.fileflow.app.sftp.HostKeyTrust
import com.engemaa.fileflow.app.sftp.PassphraseNeed
import com.engemaa.fileflow.feature.browser.ports.ListingAge
import com.engemaa.fileflow.app.sftp.SftpCredentials
import com.engemaa.fileflow.app.sftp.SftpErrors
import com.engemaa.fileflow.app.sftp.SftpPaths
import com.engemaa.fileflow.app.data.StorageErrorWords
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.app.sftp.SftpStorageProvider
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.res.stringResource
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
import com.engemaa.fileflow.app.R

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
@OptIn(ExperimentalLayoutApi::class)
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
            text = stringResource(R.string.sftp_intro),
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
                            stringResource(
                                R.string.sftp_last_opened,
                                ListingAge.words(
                                    context,
                                    ListingAge.of(used, System.currentTimeMillis()),
                                ),
                            )
                        } ?: stringResource(R.string.sftp_never_opened),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = when {
                            connection.auth == SftpAuth.KEY && store.hasKey(connection.id) ->
                                stringResource(
                                    if (store.hasKeyPassphrase(connection.id)) {
                                        R.string.sftp_key_kept_passphrase
                                    } else {
                                        R.string.sftp_key_kept
                                    },
                                )
                            connection.auth == SftpAuth.KEY ->
                                stringResource(R.string.sftp_no_key_yet)
                            store.hasPassword(connection.id) ->
                                stringResource(R.string.sftp_password_kept)
                            else -> stringResource(R.string.sftp_no_password_kept)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // Four buttons wrap rather than share one line: in Arabic "Delete" was
                    // squeezed into a column one letter wide, which named nothing.
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Button(
                            onClick = { onBrowse(connection) },
                            enabled = if (connection.auth == SftpAuth.KEY) {
                                store.hasKey(connection.id)
                            } else {
                                store.hasPassword(connection.id)
                            },
                        ) { Text(stringResource(R.string.sftp_open)) }
                        OutlinedButton(onClick = { editing = connection }) {
                            Text(stringResource(R.string.sftp_change))
                        }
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
                                        signedIn = false,
                                        failure = if (connection.auth == SftpAuth.KEY) {
                                            LoginFailure.NoKey
                                        } else {
                                            LoginFailure.NoPassword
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
                                stringResource(
                                    if (testing == connection.id) {
                                        R.string.sftp_testing
                                    } else {
                                        R.string.sftp_test_login
                                    },
                                ),
                            )
                        }
                        TextButton(onClick = { deleting = connection }) {
                            Text(stringResource(R.string.sftp_delete))
                        }
                    }
                    testResult?.takeIf { it.first == connection.id }?.let { (_, result) ->
                        Text(
                            text = result.describe(context),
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
                stringResource(R.string.sftp_no_servers),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Button(onClick = { editing = newConnection() }) {
            Text(stringResource(R.string.sftp_add_server))
        }
        if (connections.isNotEmpty()) {
            TextButton(onClick = { confirmingForget = true }) {
                Text(stringResource(R.string.sftp_forget_everything))
            }
        }

        Text(
            text = stringResource(R.string.sftp_test_note),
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
            title = { Text(stringResource(R.string.sftp_delete_title)) },
            text = { Text(stringResource(R.string.sftp_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        store.delete(connection.id)
                        connections = store.all()
                        deleting = null
                    },
                ) { Text(stringResource(R.string.sftp_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.sftp_keep))
                }
            },
        )
    }

    if (confirmingForget) {
        AlertDialog(
            onDismissRequest = { confirmingForget = false },
            title = { Text(stringResource(R.string.sftp_forget_title)) },
            text = { Text(stringResource(R.string.sftp_forget_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        store.forgetEverything()
                        connections = store.all()
                        confirmingForget = false
                    },
                ) { Text(stringResource(R.string.sftp_forget_everything)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingForget = false }) {
                    Text(stringResource(R.string.sftp_cancel))
                }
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
                keyProblem = context.getString(R.string.sftp_key_not_openssh)
                keyText = ""
                return@launch
            }
            keyProblem = null
            keyText = text
            keyLabel = SftpKeys.labelFor(displayNameOf(context, uri), text)
            // What the file itself says about a passphrase, said as what it is:
            // a statement about the file, not a guess about whether one is needed.
            keyHint = context.getString(
                when (SftpKeys.passphraseNeed(text)) {
                    PassphraseNeed.REQUIRED -> R.string.sftp_key_encrypted
                    PassphraseNeed.UNKNOWN -> R.string.sftp_key_unknown_passphrase
                    PassphraseNeed.NONE -> R.string.sftp_key_no_passphrase
                },
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (existing) R.string.sftp_change_server else R.string.sftp_add_server,
                ),
            )
        },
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
                    label = { Text(stringResource(R.string.sftp_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.host,
                    onValueChange = { draft = draft.copy(host = it.trim()) },
                    label = { Text(stringResource(R.string.sftp_host)) },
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
                        label = { Text(stringResource(R.string.sftp_port)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(0.4f),
                    )
                    OutlinedTextField(
                        value = draft.user,
                        onValueChange = { draft = draft.copy(user = it) },
                        label = { Text(stringResource(R.string.sftp_user)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = draft.startPath,
                    onValueChange = { draft = draft.copy(startPath = it.trim()) },
                    label = { Text(stringResource(R.string.sftp_folder)) },
                    placeholder = { Text(stringResource(R.string.sftp_folder_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.sftp_folder_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.sftp_sign_in_with),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val passwordChosen = draft.auth == SftpAuth.PASSWORD
                    if (passwordChosen) {
                        Button(onClick = {}) { Text(stringResource(R.string.sftp_password)) }
                    } else {
                        OutlinedButton(
                            onClick = { draft = draft.copy(auth = SftpAuth.PASSWORD) },
                        ) { Text(stringResource(R.string.sftp_password)) }
                    }
                    if (passwordChosen) {
                        OutlinedButton(
                            onClick = { draft = draft.copy(auth = SftpAuth.KEY) },
                        ) { Text(stringResource(R.string.sftp_key_file)) }
                    } else {
                        Button(onClick = {}) { Text(stringResource(R.string.sftp_key_file)) }
                    }
                }
                if (draft.auth == SftpAuth.PASSWORD) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = {
                            Text(
                                stringResource(
                                    if (existing) {
                                        R.string.sftp_password_keep
                                    } else {
                                        R.string.sftp_password
                                    },
                                ),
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
                                stringResource(
                                    when {
                                        readingKey -> R.string.sftp_reading_file
                                        keyText.isNotEmpty() -> R.string.sftp_choose_another_key
                                        else -> R.string.sftp_choose_key_file
                                    },
                                ),
                            )
                        }
                        Text(
                            text = when {
                                keyLabel.isNotEmpty() -> " " + keyLabel
                                hasKeptKey -> stringResource(R.string.sftp_key_kept_server)
                                else -> stringResource(R.string.sftp_no_key)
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
                        label = { Text(stringResource(R.string.sftp_passphrase)) },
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
                        stringResource(R.string.sftp_key_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { onCheck(draft) },
                        enabled = usable && !checking,
                    ) {
                        Text(
                            stringResource(
                                if (checking) R.string.sftp_checking else R.string.sftp_check_server,
                            ),
                        )
                    }
                    Text(
                        stringResource(R.string.sftp_check_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                check?.let { result ->
                    Text(
                        text = result.describe(context),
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
            ) { Text(stringResource(R.string.sftp_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.sftp_cancel)) }
        },
    )
}

/**
 * What a login test found, as data rather than as a sentence.
 *
 * The sentence is made where it is shown, in the language the app is speaking. [failure] is
 * the server's own complaint, mapped to plain words by SftpErrors, and that mapping is still
 * English: it is the storage-error chunk.
 */
internal sealed interface LoginFailure {
    /** Nothing is saved to sign in with, and the settings say which of the two is missing. */
    data object NoKey : LoginFailure
    data object NoPassword : LoginFailure

    /** The server said no, or could not be reached: the kind, for the screen to word. */
    data class Server(val kind: StorageErrorKind?) : LoginFailure
}

internal data class LoginTest(
    val signedIn: Boolean,
    val items: Int = 0,
    val failure: LoginFailure? = null,
) {
    /** What the row under the server says. */
    fun describe(context: Context): String = if (signedIn) {
        if (items == 0) {
            context.getString(R.string.sftp_test_empty)
        } else {
            context.resources.getQuantityString(R.plurals.sftp_test_items, items, items)
        }
    } else {
        val reason = when (failure) {
            LoginFailure.NoKey -> context.getString(R.string.sftp_no_key_error)
            LoginFailure.NoPassword -> context.getString(R.string.sftp_no_password_error)
            is LoginFailure.Server ->
                StorageErrorWords(context).forKind(failure.kind)
            null -> ""
        }
        context.getString(R.string.sftp_test_failed, reason)
    }
}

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
        LoginTest(signedIn = true, items = entries.size)
    } catch (error: Exception) {
        val mapped = SftpErrors.map(error)
        LoginTest(signedIn = false, failure = LoginFailure.Server(mapped.kind))
    } finally {
        provider.close()
    }
}

/**
 * What the reachability check found, as a reason rather than as a sentence.
 *
 * The sentence is made where it is shown, so this stays free of any language and the test
 * that calls it needs no Context.
 */
internal data class ServerCheck(
    val reachable: Boolean,
    val reason: Reason,
    val banner: String = "",
) {
    /** What the row under the check button says. */
    fun describe(context: Context): String = when (reason) {
        Reason.INCOMPLETE -> context.getString(R.string.sftp_check_incomplete)
        Reason.SSH -> context.getString(R.string.sftp_check_answered, banner)
        Reason.NOT_SSH -> context.getString(R.string.sftp_check_not_ssh)
        Reason.NOTHING -> context.getString(R.string.sftp_check_nothing)
    }

    /** Why the check came out the way it did. */
    enum class Reason {
        /** The address or the port is not complete. */
        INCOMPLETE,

        /** Something answered and spoke SSH. */
        SSH,

        /** Something answered, but not in SSH. */
        NOT_SSH,

        /** Nothing answered. */
        NOTHING,
    }
}

/**
 * Opens a TCP connection and reads the SSH banner.
 *
 * That is all it proves: the address answers, something speaks SSH there, and which
 * SSH it says it is. It does not prove the user or the password, and it says so.
 */
internal suspend fun checkServer(host: String, port: Int): ServerCheck = withContext(Dispatchers.IO) {
    if (host.isBlank() || port !in 1..65535) {
        return@withContext ServerCheck(false, ServerCheck.Reason.INCOMPLETE)
    }
    try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), 8000)
            socket.soTimeout = 8000
            val banner = socket.getInputStream().bufferedReader().readLine().orEmpty()
            if (banner.startsWith("SSH-")) {
                ServerCheck(true, ServerCheck.Reason.SSH, banner.trim())
            } else {
                ServerCheck(false, ServerCheck.Reason.NOT_SSH)
            }
        }
    } catch (error: Exception) {
        ServerCheck(false, ServerCheck.Reason.NOTHING)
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
        Text(
            stringResource(R.string.sftp_offline_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            stringResource(R.string.sftp_offline_body, name),
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRetry) { Text(stringResource(R.string.sftp_try_again)) }
            TextButton(onClick = onBack) { Text(stringResource(R.string.sftp_back)) }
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
        Text(
            stringResource(R.string.sftp_nothing_to_sign_in, name),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            stringResource(R.string.sftp_no_password_body),
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onBack) { Text(stringResource(R.string.sftp_back)) }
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
