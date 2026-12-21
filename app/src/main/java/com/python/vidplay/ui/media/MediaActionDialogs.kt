package com.python.vidplay.ui.media

import android.media.MediaMetadataRetriever
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.python.vidplay.data.local.PlaylistWithCount
import com.python.vidplay.data.model.MediaItem
import com.python.vidplay.media.Mp3ExportUiState
import com.python.vidplay.media.TrimUiState
import com.python.vidplay.ui.theme.AppIcons
import com.python.vidplay.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun RenameMediaDialog(
    item: MediaItem,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val initialBase = remember(item) { item.displayName.substringBeforeLast('.').ifBlank { item.title } }
    val ext = remember(item) { item.displayName.substringAfterLast('.', "") }
    var baseName by remember(item) { mutableStateOf(initialBase) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename File") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = baseName,
                    onValueChange = { baseName = it },
                    label = { Text("File name") },
                    suffix = if (ext.isNotEmpty()) ({ Text(".$ext") }) else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_media_input")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(baseName) },
                enabled = baseName.trim().isNotEmpty(),
                modifier = Modifier.testTag("rename_media_confirm")
            ) {
                Text("Rename")
            }
        }
    )
}

@Composable
fun DeleteMediaDialog(
    item: MediaItem,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete file?") },
        text = { Text("Delete \"${item.displayName}\" from your device? On Android 10+, the system will ask you to confirm.") },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("delete_media_confirm")
            ) {
                Text("Delete")
            }
        }
    )
}

@Composable
fun MoveToVaultConfirmDialog(
    item: MediaItem,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to Private Folder?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("\"${item.title}\" will be copied into app-private storage, verified with SHA-256, and removed from your public library.")
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                ) {
                    Text(
                        text = "Warning: Uninstalling vidPlay or clearing app data permanently deletes all files in the Private Folder.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("move_vault_confirm")
            ) {
                Text("Move")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    item: MediaItem,
    playlists: List<PlaylistWithCount>,
    onSelectPlaylist: (Long, String) -> Unit,
    onCreatePlaylistWithItem: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AddToPlaylistSheet(
        subtitleText = item.title,
        playlists = playlists,
        onSelectPlaylist = onSelectPlaylist,
        onCreatePlaylistWithItem = onCreatePlaylistWithItem,
        onDismiss = onDismiss
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    subtitleText: String,
    playlists: List<PlaylistWithCount>,
    onSelectPlaylist: (Long, String) -> Unit,
    onCreatePlaylistWithItem: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var showNewInput by remember { mutableStateOf(playlists.isEmpty()) }
    var newName by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(AppIcons.PlaylistAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Add to Playlist", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (playlists.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(playlists, key = { it.id }) { row ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectPlaylist(row.id, row.name)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(row.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${row.itemCount} items",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (showNewInput) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("New playlist name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newName.trim().isNotEmpty()) {
                                onCreatePlaylistWithItem(newName.trim())
                                onDismiss()
                            }
                        },
                        enabled = newName.trim().isNotEmpty()
                    ) {
                        Text("Create")
                    }
                }
            } else {
                OutlinedButton(
                    onClick = { showNewInput = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Playlist")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoTrimSheet(
    item: MediaItem,
    trimState: TrimUiState,
    onStartTrim: (startMs: Long, endMs: Long) -> Unit,
    onCancelTrim: () -> Unit,
    onPlayOutput: (uriString: String, title: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var durationMs by remember(item) { mutableLongStateOf(item.durationMs) }

    LaunchedEffect(item) {
        if (durationMs <= 0L) {
            val probed = withContext(Dispatchers.IO) {
                runCatching {
                    val mmr = MediaMetadataRetriever()
                    mmr.setDataSource(context, item.uri)
                    val d = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    mmr.release()
                    d
                }.getOrDefault(0L)
            }
            if (probed > 0L) durationMs = probed
        }
    }

    val safeDuration = durationMs.coerceAtLeast(1000L)
    var startMs by remember(item, safeDuration) { mutableLongStateOf(0L) }
    var endMs by remember(item, safeDuration) { mutableLongStateOf(safeDuration) }

    LaunchedEffect(safeDuration) {
        if (endMs > safeDuration || endMs <= 0L) {
            endMs = safeDuration
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = {
            if (trimState !is TrimUiState.Running) {
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(AppIcons.ContentCut, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Trim Video", style = MaterialTheme.typography.titleLarge)
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Saves a new clip to Movies/vidPlay. Your original file is never altered.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (trimState) {
                is TrimUiState.Idle, is TrimUiState.Error -> {
                    if (trimState is TrimUiState.Error) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(trimState.message, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Start: ${FormatUtils.formatDuration(startMs)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text("Clip: ${FormatUtils.formatDuration((endMs - startMs).coerceAtLeast(0L))}", style = MaterialTheme.typography.labelMedium)
                        Text("End: ${FormatUtils.formatDuration(endMs)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }

                    RangeSlider(
                        value = (startMs.toFloat() / safeDuration.toFloat())..(endMs.toFloat() / safeDuration.toFloat()),
                        onValueChange = { range ->
                            val newStart = (range.start * safeDuration).toLong().coerceIn(0L, safeDuration - 300L)
                            val newEnd = (range.endInclusive * safeDuration).toLong().coerceIn(newStart + 300L, safeDuration)
                            startMs = newStart
                            endMs = newEnd
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { startMs = (startMs - 1000L).coerceAtLeast(0L) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Start -1s") }
                        OutlinedButton(
                            onClick = { startMs = (startMs + 1000L).coerceAtMost(endMs - 300L) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Start +1s") }
                        OutlinedButton(
                            onClick = { endMs = (endMs - 1000L).coerceAtLeast(startMs + 300L) },
                            modifier = Modifier.weight(1f)
                        ) { Text("End -1s") }
                        OutlinedButton(
                            onClick = { endMs = (endMs + 1000L).coerceAtMost(safeDuration) },
                            modifier = Modifier.weight(1f)
                        ) { Text("End +1s") }
                    }

                    Button(
                        onClick = { onStartTrim(startMs, endMs) },
                        enabled = endMs > startMs + 250L && durationMs > 0L,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("start_trim_button")
                    ) {
                        Text("Save Trimmed Video")
                    }
                }

                is TrimUiState.Running -> {
                    Text("Trimming… ${trimState.progressPercent}%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    LinearProgressIndicator(
                        progress = { trimState.progressPercent / 100f },
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                    OutlinedButton(
                        onClick = onCancelTrim,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel")
                    }
                }

                is TrimUiState.Completed -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(AppIcons.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Trimmed video saved", style = MaterialTheme.typography.titleSmall)
                                Text(trimState.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                            Text("Close")
                        }
                        Button(
                            onClick = {
                                onPlayOutput(trimState.outputUri, trimState.displayName)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play Clip")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConvertToMp3Sheet(
    item: MediaItem,
    exportState: Mp3ExportUiState,
    onStartConvert: (bitrateKbps: Int) -> Unit,
    onCancelConvert: () -> Unit,
    onPlayOutput: (uriString: String, title: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedBitrate by remember { mutableStateOf(192) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = {
            if (exportState !is Mp3ExportUiState.Running) {
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(AppIcons.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Convert Video to MP3", style = MaterialTheme.typography.titleLarge)
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Decodes audio and encodes MP3 with LAME to Music/vidPlay. Your original video is never modified.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (exportState) {
                is Mp3ExportUiState.Idle, is Mp3ExportUiState.Error -> {
                    if (exportState is Mp3ExportUiState.Error) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(exportState.message, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    Text("MP3 Bitrate", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(128, 192, 320).forEach { kbps ->
                            FilterChip(
                                selected = selectedBitrate == kbps,
                                onClick = { selectedBitrate = kbps },
                                label = { Text("$kbps kbps") }
                            )
                        }
                    }

                    Button(
                        onClick = { onStartConvert(selectedBitrate) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("start_mp3_convert_button")
                    ) {
                        Text("Convert to MP3")
                    }
                }

                is Mp3ExportUiState.Running -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(exportState.stage, style = MaterialTheme.typography.bodyMedium)
                        Text("${exportState.progressPercent}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    LinearProgressIndicator(
                        progress = { exportState.progressPercent / 100f },
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                    OutlinedButton(
                        onClick = onCancelConvert,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cancel_mp3_convert_button")
                    ) {
                        Text("Cancel")
                    }
                }

                is Mp3ExportUiState.Completed -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(AppIcons.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("MP3 saved", style = MaterialTheme.typography.titleSmall)
                                Text(exportState.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                            Text("Close")
                        }
                        Button(
                            onClick = {
                                onPlayOutput(exportState.outputUri, exportState.displayName)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play MP3")
                        }
                    }
                }
            }
        }
    }
}
