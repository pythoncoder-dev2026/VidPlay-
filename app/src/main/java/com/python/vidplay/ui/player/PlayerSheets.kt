package com.python.vidplay.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.python.vidplay.data.model.AspectRatioMode
import com.python.vidplay.data.model.RepeatMode
import com.python.vidplay.data.model.SleepTimerMode
import com.python.vidplay.data.model.SubtitleSizePreset
import com.python.vidplay.data.model.TrackOption
import com.python.vidplay.player.EqualizerState
import com.python.vidplay.ui.theme.AppIcons
import com.python.vidplay.ui.theme.tvFocusHighlight
import com.python.vidplay.util.FormatUtils
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubtitleSettingsSheet(
    subtitleTracks: List<TrackOption>,
    subtitleDelayUs: Long,
    subtitleSizePreset: SubtitleSizePreset,
    externalSubtitleUri: String?,
    onSelectTrack: (Int) -> Unit,
    onPickExternalSrt: () -> Unit,
    onChangeDelayUs: (Long) -> Unit,
    onSelectSizePreset: (SubtitleSizePreset) -> Unit,
    onDismiss: () -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Subtitles,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("Subtitles", style = MaterialTheme.typography.titleLarge)
                }
                OutlinedButton(
                    onClick = onPickExternalSrt,
                    modifier = Modifier
                        .tvFocusHighlight(RoundedCornerShape(24.dp))
                        .testTag("load_srt_button")
                ) {
                    Icon(AppIcons.ClosedCaption, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Load .srt")
                }
            }

            if (externalSubtitleUri != null) {
                Text(
                    text = "External subtitle loaded",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = "Tracks",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (subtitleTracks.isEmpty()) {
                Text(
                    text = "No embedded subtitle tracks. Load an external .srt file above.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(subtitleTracks, key = { it.id }) { track ->
                        TrackRow(
                            track = track,
                            onClick = { onSelectTrack(track.id) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            val delaySec = subtitleDelayUs / 1_000_000.0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Subtitle Sync Delay", style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = String.format(Locale.US, "%+.1fs", delaySec),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (subtitleDelayUs != 0L) {
                        TextButton(
                            onClick = { onChangeDelayUs(0L) },
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(20.dp))
                        ) {
                            Icon(AppIcons.RestartAlt, contentDescription = "Reset delay", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { onChangeDelayUs(subtitleDelayUs - 500_000L) },
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusHighlight(RoundedCornerShape(24.dp))
                ) { Text("-0.5s") }
                OutlinedButton(
                    onClick = { onChangeDelayUs(subtitleDelayUs - 100_000L) },
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusHighlight(RoundedCornerShape(24.dp))
                ) {
                    Icon(AppIcons.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("0.1s")
                }
                OutlinedButton(
                    onClick = { onChangeDelayUs(subtitleDelayUs + 100_000L) },
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusHighlight(RoundedCornerShape(24.dp))
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("0.1s")
                }
                OutlinedButton(
                    onClick = { onChangeDelayUs(subtitleDelayUs + 500_000L) },
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusHighlight(RoundedCornerShape(24.dp))
                ) { Text("+0.5s") }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text("Text Size", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SubtitleSizePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = preset == subtitleSizePreset,
                        onClick = { onSelectSizePreset(preset) },
                        label = { Text(preset.label) },
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(8.dp))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioAndDecoderSheet(
    audioTracks: List<TrackOption>,
    hardwareDecodingEnabled: Boolean,
    usingSoftwareFallback: Boolean,
    onSelectAudioTrack: (Int) -> Unit,
    onToggleHardwareDecoding: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(AppIcons.Audiotrack, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Audio & Decoder", style = MaterialTheme.typography.titleLarge)
            }

            Text(
                text = "Audio Tracks",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (audioTracks.isEmpty()) {
                Text(
                    text = "Default audio stream active",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(audioTracks, key = { it.id }) { track ->
                        TrackRow(
                            track = track,
                            onClick = { onSelectAudioTrack(track.id) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AppIcons.Memory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Hardware Decoding", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (usingSoftwareFallback) {
                                "Software fallback active for this file"
                            } else if (hardwareDecodingEnabled) {
                                "HW+ acceleration with automatic SW fallback"
                            } else {
                                "Software decoding forced"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = hardwareDecodingEnabled && !usingSoftwareFallback,
                        onCheckedChange = onToggleHardwareDecoding,
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(16.dp))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SpeedAndAspectSheet(
    currentSpeed: Float,
    currentAspectMode: AspectRatioMode,
    onSelectSpeed: (Float) -> Unit,
    onSelectAspectMode: (AspectRatioMode) -> Unit,
    onDismiss: () -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(AppIcons.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Playback Speed", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    text = String.format(Locale.US, "%.2fx", currentSpeed),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Slider(
                value = currentSpeed,
                onValueChange = { raw ->
                    val snapped = (kotlin.math.round(raw * 20f) / 20f).coerceIn(0.25f, 4.0f)
                    onSelectSpeed(snapped)
                },
                valueRange = 0.25f..4.0f
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f).forEach { preset ->
                    FilterChip(
                        selected = kotlin.math.abs(currentSpeed - preset) < 0.03f,
                        onClick = { onSelectSpeed(preset) },
                        label = {
                            Text(
                                text = "${preset}x".replace(".0x", "x"),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(8.dp))
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(AppIcons.AspectRatio, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Aspect Ratio", style = MaterialTheme.typography.titleMedium)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AspectRatioMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == currentAspectMode,
                        onClick = { onSelectAspectMode(mode) },
                        label = { Text(mode.label) },
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(8.dp))
                    )
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusHighlight(RoundedCornerShape(24.dp))
            ) {
                Text("Done")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerAndBoostSheet(
    equalizer: EqualizerState,
    volumeBoostPercent: Int,
    volumeBoostLimitPercent: Int = 200,
    onSetVolumeBoost: (Int) -> Unit,
    onToggleEqualizer: (Boolean) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onChangePreAmp: (Float) -> Unit,
    onChangeBand: (Int, Float) -> Unit,
    onDismiss: () -> Unit
) {
    val safeLimit = volumeBoostLimitPercent.coerceIn(100, 200)
    val clampedBoost = volumeBoostPercent.coerceIn(0, safeLimit)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(AppIcons.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Volume Boost", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    text = "$clampedBoost%",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (clampedBoost > 100) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            Slider(
                value = clampedBoost.toFloat(),
                onValueChange = { onSetVolumeBoost(it.roundToInt().coerceIn(0, safeLimit)) },
                valueRange = 0f..safeLimit.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = if (clampedBoost > 100) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    activeTrackColor = if (clampedBoost > 100) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("volume_boost_slider")
            )

            if (clampedBoost > 100) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Boost above 100% can cause audio clipping/distortion or speaker strain.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(AppIcons.Equalizer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Equalizer", style = MaterialTheme.typography.titleLarge)
                }
                Switch(
                    checked = equalizer.enabled,
                    onCheckedChange = onToggleEqualizer,
                    modifier = Modifier
                        .tvFocusHighlight(RoundedCornerShape(16.dp))
                        .testTag("eq_enable_switch")
                )
            }

            if (equalizer.presetNames.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    equalizer.presetNames.forEachIndexed { idx, name ->
                        FilterChip(
                            selected = equalizer.enabled && equalizer.presetIndex == idx,
                            onClick = { onSelectPreset(idx) },
                            label = { Text(name) },
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(8.dp))
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Pre-Amp", style = MaterialTheme.typography.labelLarge)
                Text(
                    String.format(Locale.US, "%+.1f dB", equalizer.preAmpDb),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = equalizer.preAmpDb,
                onValueChange = onChangePreAmp,
                valueRange = -20f..20f
            )

            equalizer.bandFrequenciesHz.forEachIndexed { idx, freqHz ->
                val level = equalizer.bandLevelsDb.getOrElse(idx) { 0f }
                val freqLabel = if (freqHz >= 1000f) {
                    "${(freqHz / 1000f).roundToInt()}kHz"
                } else {
                    "${freqHz.roundToInt()}Hz"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(freqLabel, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(48.dp))
                    Slider(
                        value = level,
                        onValueChange = { onChangeBand(idx, it) },
                        valueRange = -20f..20f,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = String.format(Locale.US, "%+.0f", level),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(34.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
    currentMode: SleepTimerMode,
    remainingMs: Long,
    onSelectSleepTimer: (SleepTimerMode, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var customMinutes by remember { mutableStateOf("25") }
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(AppIcons.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Sleep Timer", style = MaterialTheme.typography.titleLarge)
                }
                if (currentMode != SleepTimerMode.OFF) {
                    Text(
                        text = if (currentMode == SleepTimerMode.END_OF_VIDEO) "End of video" else FormatUtils.formatDuration(remainingMs),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    SleepTimerMode.OFF,
                    SleepTimerMode.MINUTES_15,
                    SleepTimerMode.MINUTES_30,
                    SleepTimerMode.MINUTES_45,
                    SleepTimerMode.MINUTES_60,
                    SleepTimerMode.END_OF_VIDEO
                ).forEach { mode ->
                    FilterChip(
                        selected = currentMode == mode,
                        onClick = {
                            onSelectSleepTimer(mode, 0)
                            onDismiss()
                        },
                        label = { Text(mode.label) },
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(8.dp))
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text("Custom Minutes", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customMinutes,
                    onValueChange = { if (it.length <= 3 && it.all(Char::isDigit)) customMinutes = it },
                    label = { Text("Minutes (1–360)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val mins = customMinutes.toIntOrNull()?.coerceIn(1, 360) ?: 15
                        onSelectSleepTimer(SleepTimerMode.CUSTOM, mins)
                        onDismiss()
                    },
                    enabled = (customMinutes.toIntOrNull() ?: 0) >= 1,
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(24.dp))
                ) {
                    Text("Set")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerMoreSheet(
    isAudioItem: Boolean,
    nightModeEnabled: Boolean,
    nightModeWarmth: Float,
    audioOnlyMode: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    isFavorite: Boolean,
    onSetNightMode: (Boolean, Float) -> Unit,
    onToggleAudioOnly: (Boolean) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onCaptureScreenshot: () -> Unit,
    onEnterPopupPlayer: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDismiss: () -> Unit,
    popupPlayerEnabled: Boolean = true
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(AppIcons.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Player Tools", style = MaterialTheme.typography.titleLarge)
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(AppIcons.NightsStay, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Night Mode Filter", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Warm amber overlay to reduce blue light",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = nightModeEnabled,
                            onCheckedChange = { onSetNightMode(it, nightModeWarmth) },
                            modifier = Modifier
                                .tvFocusHighlight(RoundedCornerShape(16.dp))
                                .testTag("night_mode_switch")
                        )
                    }
                    if (nightModeEnabled) {
                        Slider(
                            value = nightModeWarmth,
                            onValueChange = { onSetNightMode(true, it) },
                            valueRange = 0.1f..0.95f
                        )
                    }
                }
            }

            if (!isAudioItem) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(AppIcons.Headphones, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Audio-Only Mode", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Disable video track & keep audio playing with screen off",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = audioOnlyMode,
                            onCheckedChange = {
                                onToggleAudioOnly(it)
                                onDismiss()
                            },
                            modifier = Modifier
                                .tvFocusHighlight(RoundedCornerShape(16.dp))
                                .testTag("audio_only_switch")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusHighlight(RoundedCornerShape(24.dp))
                ) {
                    Icon(
                        AppIcons.Shuffle,
                        contentDescription = null,
                        tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (shuffleEnabled) "Shuffle On" else "Shuffle Off")
                }
                OutlinedButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusHighlight(RoundedCornerShape(24.dp))
                ) {
                    Icon(
                        imageVector = if (repeatMode == RepeatMode.ONE) AppIcons.RepeatOne else AppIcons.Repeat,
                        contentDescription = null,
                        tint = if (repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(repeatMode.label)
                }
            }

            if (!isAudioItem) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onCaptureScreenshot()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusHighlight(RoundedCornerShape(24.dp))
                            .testTag("screenshot_button")
                    ) {
                        Icon(AppIcons.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Screenshot")
                    }
                    if (popupPlayerEnabled) {
                        Button(
                            onClick = {
                                onDismiss()
                                onEnterPopupPlayer()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .tvFocusHighlight(RoundedCornerShape(24.dp))
                                .testTag("popup_player_button")
                        ) {
                            Icon(AppIcons.PictureInPicture, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Popup Player")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onToggleFavorite() },
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusHighlight(RoundedCornerShape(24.dp))
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isFavorite) "Favourited" else "Favourite")
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onAddToPlaylist()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusHighlight(RoundedCornerShape(24.dp))
                ) {
                    Icon(AppIcons.PlaylistAdd, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Playlist")
                }
            }
        }
    }
}

@Composable
private fun TrackRow(
    track: TrackOption,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (track.isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = if (track.isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .tvFocusHighlight(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = track.name,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            if (track.isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
