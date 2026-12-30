package com.engemaa.fileflow.app.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.core.archive.ArchiveCharset
import com.engemaa.fileflow.core.archive.ArchiveType
import com.engemaa.fileflow.core.archive.CompressionLevel
import com.engemaa.fileflow.core.archive.LimitBehaviour
import com.engemaa.fileflow.core.archive.OversizedFile
import com.engemaa.fileflow.feature.browser.ports.ArchiveOptions

/**
 * The archive settings, on a page of their own.
 *
 * He asked for two things here that are not about one archive: what an extraction does when it
 * passes the size limit he set for it, and the answers a new archive starts with so the same
 * choices are not made again every time. Both are his to set and both are remembered.
 *
 * The password is not among the defaults and the page says so. He asked for it to be, and he
 * also set the rule that a password is never stored and never logged; a preferences file is
 * plain text on the disk, so the rule wins and the box on the creation screen stays empty.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArchiveSettingsScreen(
    options: ArchiveOptions,
    onChange: (ArchiveOptions) -> Unit,
    /** The formats the app is set to offer; a default that is switched off is not offered. */
    enabledTypes: List<ArchiveType>,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val defaults = options.defaults
    var exceptionsText by remember { mutableStateOf("") }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.archive_settings_back),
                    )
                }
                Text(
                    text = stringResource(R.string.archive_settings_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            HorizontalDivider()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionHeading(stringResource(R.string.archive_settings_limits))
                Text(
                    text = stringResource(R.string.archive_settings_limits_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = options.limitBehaviour == LimitBehaviour.STOP,
                        onClick = {
                            onChange(options.copy(limitBehaviour = LimitBehaviour.STOP))
                        },
                        label = { Text(stringResource(R.string.archive_settings_limit_stop)) },
                    )
                    FilterChip(
                        selected = options.limitBehaviour == LimitBehaviour.ASK,
                        onClick = {
                            onChange(options.copy(limitBehaviour = LimitBehaviour.ASK))
                        },
                        label = { Text(stringResource(R.string.archive_settings_limit_ask)) },
                    )
                }

                Label(stringResource(R.string.archive_settings_oversized))
                Text(
                    text = stringResource(R.string.archive_settings_oversized_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OversizedFile.entries.forEach { choice ->
                        FilterChip(
                            selected = options.oversizedFile == choice,
                            onClick = { onChange(options.copy(oversizedFile = choice)) },
                            label = { Text(stringResource(choice.labelRes())) },
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                SectionHeading(stringResource(R.string.archive_settings_creation))
                Text(
                    text = stringResource(R.string.archive_settings_creation_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Label(stringResource(R.string.archive_settings_format))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    enabledTypes.forEach { type ->
                        FilterChip(
                            selected = defaults.type == type,
                            onClick = {
                                onChange(options.copy(defaults = defaults.copy(type = type)))
                            },
                            label = { Text(type.label) },
                        )
                    }
                }

                Label(stringResource(R.string.archive_settings_level))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompressionLevel.entries.forEach { level ->
                        FilterChip(
                            selected = defaults.level == level,
                            onClick = {
                                onChange(options.copy(defaults = defaults.copy(level = level)))
                            },
                            label = { Text(stringResource(level.labelRes())) },
                        )
                    }
                }

                Label(stringResource(R.string.archive_settings_split))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SplitChoice.entries.forEach { choice ->
                        FilterChip(
                            selected = defaults.splitBytes == choice.bytes,
                            onClick = {
                                onChange(
                                    options.copy(
                                        defaults = defaults.copy(splitBytes = choice.bytes),
                                    ),
                                )
                            },
                            label = { Text(stringResource(choice.labelRes())) },
                        )
                    }
                }

                Label(stringResource(R.string.archive_settings_charset))
                Text(
                    text = stringResource(R.string.archive_settings_charset_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Only the charsets this phone actually has: a choice that cannot be
                    // honoured is worse than one that is not offered.
                    ArchiveCharset.usable().forEach { charset ->
                        FilterChip(
                            selected = options.zipCharset == charset,
                            onClick = { onChange(options.copy(zipCharset = charset)) },
                            label = { Text(stringResource(charset.labelRes())) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.archive_settings_wrap),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(R.string.archive_settings_wrap_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = defaults.wrapInFolder,
                        onCheckedChange = { on ->
                            onChange(options.copy(defaults = defaults.copy(wrapInFolder = on)))
                        },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.archive_settings_store_compressed),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(R.string.archive_settings_store_compressed_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = defaults.storeAlreadyCompressed,
                        onCheckedChange = { on ->
                            onChange(
                                options.copy(
                                    defaults = defaults.copy(storeAlreadyCompressed = on),
                                ),
                            )
                        },
                    )
                }

                Label(stringResource(R.string.archive_settings_name))
                OutlinedTextField(
                    value = defaults.name,
                    onValueChange = { typed ->
                        onChange(options.copy(defaults = defaults.copy(name = typed)))
                    },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.archive_settings_name_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Label(stringResource(R.string.archive_settings_exceptions))
                Text(
                    text = stringResource(R.string.archive_settings_exceptions_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = exceptionsText,
                        onValueChange = { exceptionsText = it },
                        singleLine = true,
                        placeholder = {
                            Text(stringResource(R.string.archive_settings_exceptions_hint))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            val added = exceptionsText.trim()
                            if (added.isNotEmpty()) {
                                onChange(
                                    options.copy(
                                        defaults = defaults.copy(
                                            exceptions = (defaults.exceptions + added),
                                        ).cleanExceptions(),
                                    ),
                                )
                                exceptionsText = ""
                            }
                        },
                    ) {
                        Text(stringResource(R.string.archive_settings_add))
                    }
                }
                if (defaults.exceptions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        defaults.exceptions.forEach { pattern ->
                            FilterChip(
                                selected = true,
                                onClick = {
                                    onChange(
                                        options.copy(
                                            defaults = defaults.copy(
                                                exceptions = defaults.exceptions - pattern,
                                            ),
                                        ),
                                    )
                                },
                                label = { Text(pattern) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.archive_settings_no_password),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onBack) {
                    Text(stringResource(R.string.archive_settings_done))
                }
            }
        }
    }
}

/** The split sizes he can choose between, with "one file" as the first. */
private enum class SplitChoice(val bytes: Long?) {
    NONE(null),
    HUNDRED_MB(100L * 1024 * 1024),
    FIVE_HUNDRED_MB(500L * 1024 * 1024),
    ONE_GB(1024L * 1024 * 1024),
    ;

    @androidx.annotation.StringRes
    fun labelRes(): Int = when (this) {
        NONE -> R.string.archive_settings_split_none
        HUNDRED_MB -> R.string.archive_settings_split_100
        FIVE_HUNDRED_MB -> R.string.archive_settings_split_500
        ONE_GB -> R.string.archive_settings_split_1g
    }
}

/** The name of a compression level in the language that is on. */
@androidx.annotation.StringRes
private fun OversizedFile.labelRes(): Int = when (this) {
    OversizedFile.STOP -> R.string.archive_settings_oversized_stop
    OversizedFile.SKIP -> R.string.archive_settings_oversized_skip
}

private fun ArchiveCharset.labelRes(): Int = when (this) {
    ArchiveCharset.UTF8 -> R.string.archive_charset_utf8
    ArchiveCharset.WINDOWS_1252 -> R.string.archive_charset_western
    ArchiveCharset.WINDOWS_1251 -> R.string.archive_charset_cyrillic_windows
    ArchiveCharset.DOS_CYRILLIC -> R.string.archive_charset_cyrillic_dos
    ArchiveCharset.LATIN_1 -> R.string.archive_charset_latin1
}

private fun CompressionLevel.labelRes(): Int = when (this) {
    CompressionLevel.STORE -> R.string.archive_level_store
    CompressionLevel.FAST -> R.string.archive_level_fast
    CompressionLevel.NORMAL -> R.string.archive_level_normal
    CompressionLevel.MAXIMUM -> R.string.archive_level_maximum
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun Label(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge)
}
