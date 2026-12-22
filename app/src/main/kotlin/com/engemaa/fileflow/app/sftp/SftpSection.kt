package com.engemaa.fileflow.app.sftp

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.app.data.StorageErrorWords
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.feature.browser.ports.ListingAge
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    // Which server is being edited, kept across the screen being rebuilt so
    // turning the phone does not throw the editor away. The draft itself is
    // kept the same way, in the editor; secrets are not.
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingNew by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<SftpConnection?>(null) }
    var confirmingForget by remember { mutableStateOf(false) }
    var sectionError by remember { mutableStateOf<String?>(null) }
    // One test at a time, named by the connection it is running for, so a result
    // is never shown under the wrong server. While it runs nothing here can be
    // changed: a test that finishes after an edit would pin the old server's
    // host key onto the new address and report on credentials that are gone.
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
        sectionError?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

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
                            enabled = testing == null && if (connection.auth == SftpAuth.KEY) {
                                store.hasKey(connection.id)
                            } else {
                                store.hasPassword(connection.id)
                            },
                        ) { Text(stringResource(R.string.sftp_open)) }
                        OutlinedButton(
                            onClick = {
                                editingNew = false
                                editingId = connection.id
                            },
                            enabled = testing == null,
                        ) {
                            Text(stringResource(R.string.sftp_change))
                        }
                        OutlinedButton(
                            onClick = {
                                testing = connection.id
                                testResult = null
                                scope.launch {
                                    try {
                                        // Reading the kept secret is Keystore
                                        // work, not screen work.
                                        val credentials = withContext(Dispatchers.IO) {
                                            if (connection.auth == SftpAuth.KEY) {
                                                SftpCredentials(
                                                    keyText = store.keyText(connection.id),
                                                    keyPassphrase =
                                                        store.keyPassphrase(connection.id),
                                                )
                                            } else {
                                                SftpCredentials(
                                                    password = store.password(connection.id),
                                                )
                                            }
                                        }
                                        val result = if (!credentials.usable) {
                                            LoginTest(
                                                signedIn = false,
                                                failure = if (connection.auth == SftpAuth.KEY) {
                                                    LoginFailure.NoKey
                                                } else {
                                                    LoginFailure.NoPassword
                                                },
                                            )
                                        } else {
                                            testLogin(
                                                connection = connection,
                                                credentials = credentials,
                                                remembered = {
                                                    store.find(connection.id)?.fingerprint
                                                },
                                                acceptKey = { fingerprint, replacing ->
                                                    store.rememberFingerprint(
                                                        connection.id,
                                                        fingerprint,
                                                        replacing,
                                                    )
                                                },
                                            )
                                        }
                                        testResult = connection.id to result
                                        if (result.signedIn) {
                                            // Only the server that was tested is
                                            // dated, as it still stands.
                                            val now = store.find(connection.id)
                                            if (now != null && sameServer(now, connection)) {
                                                store.markUsed(connection.id)
                                            }
                                        }
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } finally {
                                        if (testing == connection.id) testing = null
                                        connections = store.all()
                                    }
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
                        TextButton(
                            onClick = { deleting = connection },
                            enabled = testing == null,
                        ) {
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

        Button(
            onClick = {
                editingNew = true
                editingId = UUID.randomUUID().toString()
            },
            enabled = testing == null,
        ) {
            Text(stringResource(R.string.sftp_add_server))
        }
        if (connections.isNotEmpty()) {
            TextButton(
                onClick = { confirmingForget = true },
                enabled = testing == null,
            ) {
                Text(stringResource(R.string.sftp_forget_everything))
            }
        }

        Text(
            text = stringResource(R.string.sftp_test_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    val editing = editingId?.let { id ->
        if (editingNew) {
            SftpConnection(id = id, name = "", host = "", port = 22, user = "")
        } else {
            connections.firstOrNull { it.id == id }
        }
    }
    editing?.let { connection ->
        SftpEditor(
            connection = connection,
            existing = !editingNew,
            // A kept key only counts when this connection already signs in
            // with one; after a switch away and back it is gone, and the
            // editor must not pretend otherwise.
            hasKeptKey = !editingNew && connection.auth == SftpAuth.KEY &&
                store.hasKey(connection.id),
            hasKeptPassphrase = !editingNew && connection.auth == SftpAuth.KEY &&
                store.hasKeyPassphrase(connection.id),
            onSave = { save ->
                val before = store.find(save.draft.id)
                val done = withContext(Dispatchers.IO) {
                    runCatching {
                        store.save(save.draft, save.password)
                        if (save.keyText != null) {
                            val passphrase = save.keyPassphrase ?: if (save.keepKeptPassphrase) {
                                store.keyPassphrase(save.draft.id)
                            } else {
                                null
                            }
                            store.saveKey(save.draft.id, save.keyText, passphrase)
                        } else if (save.passphraseOnly && before != null) {
                            // Correcting the passphrase of the kept key. Only
                            // for the same server it was kept for: after an
                            // identity change the key itself is gone.
                            val now = store.find(save.draft.id)
                            if (now != null && sameServer(now, before) &&
                                now.auth == SftpAuth.KEY
                            ) {
                                store.saveKeyPassphrase(
                                    save.draft.id,
                                    save.keyPassphrase,
                                )
                            }
                        }
                    }.isSuccess
                }
                connections = store.all()
                if (done) {
                    if (testResult?.first == save.draft.id) testResult = null
                    sectionError = null
                    editingId = null
                }
                done
            },
            onDismiss = { editingId = null },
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
                        val done = runCatching { store.delete(connection.id) }.isSuccess
                        if (done) {
                            if (testResult?.first == connection.id) testResult = null
                            sectionError = null
                        } else {
                            sectionError = context.getString(R.string.sftp_store_failed)
                        }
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
                        val done = runCatching { store.forgetEverything() }.isSuccess
                        if (done) {
                            testResult = null
                            sectionError = null
                        } else {
                            sectionError = context.getString(R.string.sftp_store_failed)
                        }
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

/** Whether two records still name the same server, user and way in. */
private fun sameServer(a: SftpConnection, b: SftpConnection): Boolean =
    a.host.equals(b.host, ignoreCase = true) && a.port == b.port &&
        a.user == b.user && a.auth == b.auth

/** What the editor hands over to be saved. A null password keeps the kept one. */
private data class SftpSave(
    val draft: SftpConnection,
    val password: String?,
    val keyText: String?,
    val keyPassphrase: String?,
    /** The passphrase field was left empty over a kept one: keep that one. */
    val keepKeptPassphrase: Boolean,
    /** Only the passphrase of the already-kept key is being corrected. */
    val passphraseOnly: Boolean,
)

/** The editor for one connection. The password is never shown back. */
@Composable
private fun SftpEditor(
    connection: SftpConnection,
    existing: Boolean,
    hasKeptKey: Boolean,
    hasKeptPassphrase: Boolean,
    onSave: suspend (SftpSave) -> Boolean,
    onDismiss: () -> Unit,
) {
    // The draft survives the screen being rebuilt; the secrets do not, and
    // are asked for again rather than kept in saved state.
    var name by rememberSaveable(connection.id) { mutableStateOf(connection.name) }
    var host by rememberSaveable(connection.id) { mutableStateOf(connection.host) }
    var portText by rememberSaveable(connection.id) {
        mutableStateOf(connection.port.toString())
    }
    var user by rememberSaveable(connection.id) { mutableStateOf(connection.user) }
    var startPath by rememberSaveable(connection.id) {
        mutableStateOf(connection.startPath)
    }
    var authName by rememberSaveable(connection.id) {
        mutableStateOf(connection.auth.name)
    }
    var keyLabel by rememberSaveable(connection.id) {
        mutableStateOf(connection.keyLabel.orEmpty())
    }
    var fingerprint by rememberSaveable(connection.id) {
        mutableStateOf(connection.fingerprint)
    }
    var emptyPassword by rememberSaveable(connection.id) { mutableStateOf(false) }
    val auth = if (authName == SftpAuth.KEY.name) SftpAuth.KEY else SftpAuth.PASSWORD

    var password by remember(connection.id) { mutableStateOf("") }
    var keyText by remember(connection.id) { mutableStateOf("") }
    var keyPassphrase by remember(connection.id) { mutableStateOf("") }
    var pickedNeed by remember(connection.id) { mutableStateOf<PassphraseNeed?>(null) }
    var keyProblem by remember(connection.id) { mutableStateOf<String?>(null) }
    var keyHint by remember(connection.id) { mutableStateOf<String?>(null) }
    var readingKey by remember(connection.id) { mutableStateOf(false) }
    var saving by remember(connection.id) { mutableStateOf(false) }
    var saveFailed by remember(connection.id) { mutableStateOf(false) }
    // The reachability check belongs to this editor and this address: it is
    // cleared when the address changes and its answer is dropped if the
    // editor goes, so it never appears under another server.
    var check by remember(connection.id) { mutableStateOf<ServerCheck?>(null) }
    var checking by remember(connection.id) { mutableStateOf(false) }
    var checkJob by remember(connection.id) { mutableStateOf<Job?>(null) }
    DisposableEffect(connection.id) {
        onDispose { checkJob?.cancel() }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val address = SftpAddress.parse(host)
    val effectivePort = address?.second ?: portText.toIntOrNull()
    val portUsable = effectivePort != null && effectivePort in 1..65535
    val keyReady = auth == SftpAuth.PASSWORD || keyText.isNotEmpty() || hasKeptKey
    val passphraseReady = auth == SftpAuth.PASSWORD || keyText.isEmpty() ||
        pickedNeed != PassphraseNeed.REQUIRED || keyPassphrase.isNotEmpty() ||
        hasKeptPassphrase
    val usable = name.isNotBlank() && address != null && user.isNotBlank() &&
        portUsable && keyReady && passphraseReady && !readingKey && !saving
    val identityChanged = existing && address != null &&
        (!address.first.equals(connection.host, ignoreCase = true) ||
            effectivePort != connection.port || user.trim() != connection.user)

    fun addressEdited() {
        check = null
        checking = false
        checkJob?.cancel()
        checkJob = null
    }

    // The system picker is the only way in: the app never browses for a key itself.
    val keyPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        readingKey = true
        scope.launch {
            // A private key is a few kilobytes. Anything far larger is not
            // one, and reading it whole could take the app down with it.
            val read = runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                        val buffer = ByteArray(64 * 1024 + 1)
                        var total = 0
                        while (total < buffer.size) {
                            val count = stream.read(buffer, total, buffer.size - total)
                            if (count < 0) break
                            total += count
                        }
                        buffer.copyOf(total)
                    }
                    bytes to displayNameOf(context, uri)
                }
            }.getOrNull()
            readingKey = false
            val bytes = read?.first
            if (bytes != null && bytes.size > 64 * 1024) {
                keyProblem = context.getString(R.string.sftp_key_too_large)
                keyText = ""
                keyLabel = ""
                keyHint = null
                pickedNeed = null
                return@launch
            }
            val text = bytes?.toString(Charsets.UTF_8)?.trim().orEmpty()
            if (!SftpKeys.looksLikePrivateKey(text)) {
                keyProblem = context.getString(R.string.sftp_key_not_openssh)
                keyText = ""
                keyLabel = ""
                keyHint = null
                pickedNeed = null
                return@launch
            }
            keyProblem = null
            keyText = text
            keyLabel = SftpKeys.labelFor(read?.second, text)
            pickedNeed = SftpKeys.passphraseNeed(text)
            // What the file itself says about a passphrase, said as what it is:
            // a statement about the file, not a guess about whether one is needed.
            keyHint = context.getString(
                when (pickedNeed) {
                    PassphraseNeed.REQUIRED -> R.string.sftp_key_encrypted
                    PassphraseNeed.NONE -> R.string.sftp_key_no_passphrase
                    else -> R.string.sftp_key_unknown_passphrase
                },
            )
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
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
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.sftp_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = host,
                    // Not trimmed as he types: trimming is for saving, and
                    // eating characters mid-word makes some addresses and
                    // folder names impossible to type.
                    onValueChange = {
                        host = it
                        addressEdited()
                    },
                    label = { Text(stringResource(R.string.sftp_host)) },
                    singleLine = true,
                    isError = host.isNotBlank() && address == null,
                    supportingText = if (host.isNotBlank() && address == null) {
                        { Text(stringResource(R.string.sftp_host_invalid)) }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { text ->
                            portText = text.filter { it.isDigit() }.take(5)
                            addressEdited()
                        },
                        label = { Text(stringResource(R.string.sftp_port)) },
                        singleLine = true,
                        isError = portText.isNotBlank() && !portUsable,
                        supportingText = if (portText.isNotBlank() && !portUsable) {
                            { Text(stringResource(R.string.sftp_port_invalid)) }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(0.4f),
                    )
                    OutlinedTextField(
                        value = user,
                        onValueChange = { user = it },
                        label = { Text(stringResource(R.string.sftp_user)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = startPath,
                    onValueChange = { startPath = it },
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
                if (identityChanged) {
                    Text(
                        text = stringResource(R.string.sftp_identity_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (existing && auth != connection.auth) {
                    Text(
                        text = stringResource(R.string.sftp_auth_switch_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (existing && connection.fingerprint != null) {
                    if (fingerprint != null) {
                        TextButton(onClick = { fingerprint = null }) {
                            Text(stringResource(R.string.sftp_forget_host_key))
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.sftp_host_key_forgotten),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    stringResource(R.string.sftp_sign_in_with),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val passwordChosen = auth == SftpAuth.PASSWORD
                    if (passwordChosen) {
                        Button(onClick = {}) { Text(stringResource(R.string.sftp_password)) }
                    } else {
                        OutlinedButton(
                            onClick = { authName = SftpAuth.PASSWORD.name },
                        ) { Text(stringResource(R.string.sftp_password)) }
                    }
                    if (passwordChosen) {
                        OutlinedButton(
                            onClick = { authName = SftpAuth.KEY.name },
                        ) { Text(stringResource(R.string.sftp_key_file)) }
                    } else {
                        Button(onClick = {}) { Text(stringResource(R.string.sftp_key_file)) }
                    }
                }
                if (auth == SftpAuth.PASSWORD) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = {
                            Text(
                                stringResource(
                                    if (existing && connection.auth == SftpAuth.PASSWORD) {
                                        R.string.sftp_password_keep
                                    } else {
                                        R.string.sftp_password
                                    },
                                ),
                            )
                        },
                        singleLine = true,
                        enabled = !emptyPassword,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = emptyPassword,
                            onCheckedChange = { emptyPassword = it },
                        )
                        Text(
                            text = stringResource(R.string.sftp_password_empty),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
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
                        label = {
                            Text(
                                stringResource(
                                    if (hasKeptPassphrase) {
                                        R.string.sftp_passphrase_keep
                                    } else {
                                        R.string.sftp_passphrase
                                    },
                                ),
                            )
                        },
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
                        onClick = {
                            // The check needs an address and nothing else, so
                            // it can be asked before the rest is filled in.
                            val parsed = address ?: return@OutlinedButton
                            val port = effectivePort ?: return@OutlinedButton
                            check = null
                            checking = true
                            checkJob?.cancel()
                            checkJob = scope.launch {
                                try {
                                    check = checkServer(parsed.first, port)
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } finally {
                                    checking = false
                                }
                            }
                        },
                        enabled = address != null && portUsable && !checking,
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
                if (saveFailed) {
                    Text(
                        text = stringResource(R.string.sftp_save_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (saving) return@TextButton
                    saving = true
                    saveFailed = false
                    val draft = connection.copy(
                        name = name,
                        host = host,
                        port = effectivePort ?: connection.port,
                        user = user,
                        auth = auth,
                        keyLabel = keyLabel.takeIf { it.isNotEmpty() },
                        startPath = startPath,
                        fingerprint = fingerprint,
                    )
                    val save = SftpSave(
                        draft = draft,
                        password = when {
                            auth != SftpAuth.PASSWORD -> null
                            emptyPassword -> ""
                            password.isNotEmpty() -> password
                            else -> null
                        },
                        // A key picked and then abandoned by switching to
                        // password is not saved.
                        keyText = keyText.takeIf { it.isNotEmpty() && auth == SftpAuth.KEY },
                        keyPassphrase = keyPassphrase.takeIf {
                            it.isNotEmpty() && auth == SftpAuth.KEY
                        },
                        keepKeptPassphrase = auth == SftpAuth.KEY &&
                            keyText.isNotEmpty() && keyPassphrase.isEmpty() &&
                            pickedNeed != PassphraseNeed.NONE && hasKeptPassphrase,
                        passphraseOnly = auth == SftpAuth.KEY && keyText.isEmpty() &&
                            keyPassphrase.isNotEmpty() && existing &&
                            connection.auth == SftpAuth.KEY,
                    )
                    scope.launch {
                        val done = onSave(save)
                        saving = false
                        if (!done) saveFailed = true
                    }
                },
                enabled = usable,
            ) { Text(stringResource(R.string.sftp_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) {
                Text(stringResource(R.string.sftp_cancel))
            }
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
 * Signs in with the kept secret and reads the folder this server opens on.
 *
 * That is what it proves: the address, the server's key, the secret and the
 * start folder, all together. It does not prove the account can write, and
 * it does not touch a file to find out.
 */
internal suspend fun testLogin(
    connection: SftpConnection,
    credentials: SftpCredentials,
    remembered: () -> String?,
    acceptKey: (String, String?) -> Boolean,
): LoginTest = withContext(Dispatchers.IO) {
    val provider = SftpStorageProvider(
        host = connection.host,
        port = connection.port,
        user = connection.user,
        credentials = credentials,
        trust = object : HostKeyTrust {
            override fun remembered(): String? = remembered()
            override fun accept(fingerprint: String, replacing: String?): Boolean =
                acceptKey(fingerprint, replacing)
        },
        connectionId = connection.id,
    )
    try {
        val target = if (connection.startPath.isBlank()) {
            SftpPaths.ROOT
        } else {
            provider.startIdFor(connection.startPath)
                ?: throw StorageException(
                    StorageErrorKind.NOT_FOUND,
                    "The folder this server opens on is not there.",
                )
        }
        val entries = provider.list(target)
        LoginTest(signedIn = true, items = entries.size)
    } catch (cancelled: CancellationException) {
        throw cancelled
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
internal suspend fun checkServer(host: String, port: Int): ServerCheck =
    withContext(Dispatchers.IO) {
        val address = SftpAddress.parse(host)
        val effectivePort = address?.second ?: port
        if (address == null || effectivePort !in 1..65535) {
            return@withContext ServerCheck(false, ServerCheck.Reason.INCOMPLETE)
        }
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(address.first, effectivePort), 8000)
                socket.soTimeout = 8000
                // A banner is one short line. Reading without an end would
                // let whatever answers pour data into memory for ever.
                val input = socket.getInputStream()
                val line = StringBuilder()
                while (line.length < 255) {
                    val byte = input.read()
                    if (byte < 0 || byte == '\n'.code) break
                    if (byte != '\r'.code) line.append(byte.toChar())
                }
                val banner = line.toString().trim()
                if (banner.startsWith("SSH-")) {
                    ServerCheck(true, ServerCheck.Reason.SSH, banner)
                } else {
                    ServerCheck(false, ServerCheck.Reason.NOT_SSH)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            ServerCheck(false, ServerCheck.Reason.NOTHING)
        }
    }

/**
 * What is shown instead of a connection when the phone has no network.
 *
 * It says the true thing, which is about the phone and not the server, and it
 * offers the actions that can change the answer - including trying anyway,
 * because a server on the same local network can answer with no internet
 * behind it, and the phone cannot always tell.
 */
@Composable
internal fun SftpOfflineScreen(
    name: String,
    onRetry: () -> Unit,
    onTryAnyway: () -> Unit,
    onBack: () -> Unit,
) {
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
            OutlinedButton(onClick = onTryAnyway) {
                Text(stringResource(R.string.sftp_try_anyway))
            }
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
 * Shown when a server has nothing kept to sign in with: the browser cannot
 * open it, and this says why rather than failing at the connection with a
 * network error. The way to fix it is offered here, not just described.
 */
@Composable
internal fun SftpNoPasswordScreen(
    name: String,
    onBack: () -> Unit,
    onSettings: () -> Unit,
) {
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onSettings) {
                Text(stringResource(R.string.sftp_open_settings))
            }
            TextButton(onClick = onBack) { Text(stringResource(R.string.sftp_back)) }
        }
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
