package com.python.vidplay.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.python.vidplay.data.model.AspectRatioMode
import com.python.vidplay.data.model.OrientationMode
import com.python.vidplay.data.model.PopupSizePreset
import com.python.vidplay.data.model.SlideshowTransition
import com.python.vidplay.data.model.SortOption
import com.python.vidplay.data.model.SubtitleBgPreset
import com.python.vidplay.data.model.SubtitleColorPreset
import com.python.vidplay.data.model.SubtitleSizePreset
import com.python.vidplay.data.model.ThemeMode
import com.python.vidplay.data.model.ThumbnailQuality
import com.python.vidplay.data.model.ViewMode
import com.python.vidplay.ui.library.LibraryUiState
import com.python.vidplay.ui.library.LibraryViewModel
import com.python.vidplay.ui.library.SOURCE_REPO_URL
import com.python.vidplay.ui.theme.AppIcons
import com.python.vidplay.ui.theme.tvFocusHighlight
import com.python.vidplay.util.FormatUtils
import kotlin.math.roundToInt

enum class SettingsCategory(val title: String, val icon: ImageVector) {
    APPEARANCE("Appearance", AppIcons.Palette),
    PLAYER("Player", Icons.Rounded.PlayArrow),
    SUBTITLES("Subtitles", AppIcons.Subtitles),
    AUDIO("Audio", AppIcons.VolumeUp),
    POPUP_PIP("Popup and PiP", AppIcons.PictureInPicture),
    SLIDESHOW("Photos and slideshow", AppIcons.PhotoLibrary),
    LIBRARY("Library", AppIcons.Folder),
    PRIVACY("Privacy and security", Icons.Rounded.Lock),
    STORAGE("Storage", AppIcons.Storage),
    ANDROID_TV("Android TV", AppIcons.Tv),
    ABOUT("About", Icons.Rounded.Info)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: LibraryUiState,
    viewModel: LibraryViewModel,
    onBack: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    var showAboutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshThumbnailCacheSize()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isTwoPane = maxWidth >= 700.dp
        val activeCategory = selectedCategory ?: if (isTwoPane) SettingsCategory.APPEARANCE else null

        BackHandler {
            if (!isTwoPane && selectedCategory != null) {
                selectedCategory = null
            } else {
                onBack()
            }
        }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (!isTwoPane && selectedCategory != null) {
                                    selectedCategory = null
                                } else {
                                    onBack()
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .tvFocusHighlight(shape = RoundedCornerShape(24.dp))
                                .testTag("settings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    title = {
                        Text(
                            text = if (!isTwoPane && activeCategory != null) activeCategory.title else "Settings",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                )
            }
        ) { innerPadding ->
            if (isTwoPane) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .width(260.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        items(SettingsCategory.entries, key = { it.name }) { cat ->
                            val isSelected = activeCategory == cat
                            CategoryRow(
                                category = cat,
                                selected = isSelected,
                                onClick = { selectedCategory = cat }
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        SettingsCategoryDetail(
                            category = activeCategory ?: SettingsCategory.APPEARANCE,
                            uiState = uiState,
                            viewModel = viewModel,
                            onShowFullAbout = { showAboutDialog = true }
                        )
                    }
                }
            } else if (activeCategory == null) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    items(SettingsCategory.entries, key = { it.name }) { cat ->
                        CategoryRow(
                            category = cat,
                            selected = false,
                            onClick = { selectedCategory = cat }
                        )
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    SettingsCategoryDetail(
                        category = activeCategory,
                        uiState = uiState,
                        viewModel = viewModel,
                        onShowFullAbout = { showAboutDialog = true }
                    )
                }
            }
        }
    }

    if (showAboutDialog) {
        com.python.vidplay.ui.library.AboutDialog(onDismiss = { showAboutDialog = false })
    }
}

@Composable
private fun CategoryRow(
    category: SettingsCategory,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.surface
            )
            .tvFocusHighlight()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_cat_${category.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = category.icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = category.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsCategoryDetail(
    category: SettingsCategory,
    uiState: LibraryUiState,
    viewModel: LibraryViewModel,
    onShowFullAbout: () -> Unit
) {
    val prefs = uiState.preferences
    val context = LocalContext.current

    var pickerDialog by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        when (category) {
            SettingsCategory.APPEARANCE -> {
                SettingItemRow("Theme mode", prefs.themeMode.label) {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Theme mode",
                            options = ThemeMode.entries,
                            selected = prefs.themeMode,
                            label = { it.label },
                            onSelect = { viewModel.setThemeMode(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingSwitchRow(
                    title = "Use adaptive colour",
                    subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Match wallpaper colours (Android 12+)" else "Requires Android 12 or newer",
                    checked = prefs.useAdaptiveColor,
                    onCheckedChange = { viewModel.setUseAdaptiveColor(it) }
                )
                SettingItemRow("Default view", prefs.viewMode.label) {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Default view",
                            options = ViewMode.entries,
                            selected = prefs.viewMode,
                            label = { it.label },
                            onSelect = { viewModel.setViewMode(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingItemRow("Default sort order", prefs.sortOption.label) {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Default sort order",
                            options = SortOption.entries,
                            selected = prefs.sortOption,
                            label = { it.label },
                            onSelect = { viewModel.setSortOption(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
            }

            SettingsCategory.PLAYER -> {
                val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
                SettingItemRow("Default playback speed", "${prefs.defaultPlaybackSpeed}x") {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Default playback speed",
                            options = speeds,
                            selected = speeds.minByOrNull { kotlin.math.abs(it - prefs.defaultPlaybackSpeed) } ?: 1.0f,
                            label = { "${it}x" },
                            onSelect = { viewModel.setDefaultPlaybackSpeed(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingSwitchRow(
                    title = "Resume playback",
                    subtitle = "Remember last played position",
                    checked = prefs.resumePlayback,
                    onCheckedChange = { viewModel.setResumePlayback(it) }
                )
                SettingSwitchRow(
                    title = "Hardware decoding",
                    subtitle = "Use device GPU decoder with software fallback",
                    checked = prefs.hardwareDecoding,
                    onCheckedChange = { viewModel.setHardwareDecoding(it) }
                )
                SettingItemRow("Default aspect ratio", prefs.defaultAspectRatio.label) {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Default aspect ratio",
                            options = AspectRatioMode.entries,
                            selected = prefs.defaultAspectRatio,
                            label = { it.label },
                            onSelect = { viewModel.setDefaultAspectRatio(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingSwitchRow(
                    title = "Swipe gestures",
                    subtitle = "Vertical swipe for brightness & volume",
                    checked = prefs.swipeGesturesEnabled,
                    onCheckedChange = { viewModel.setSwipeGesturesEnabled(it) }
                )
                SettingSliderRow(
                    title = "Swipe sensitivity",
                    valueLabel = String.format("%.1fx", prefs.swipeSensitivity),
                    value = prefs.swipeSensitivity,
                    range = 0.4f..2.0f,
                    onValueChangeFinished = { viewModel.setSwipeSensitivity(it) }
                )
                val skipOptions = listOf(5, 10, 15, 20, 30, 60)
                SettingItemRow("Double-tap skip duration", "${prefs.doubleTapSkipSeconds} seconds") {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Double-tap skip duration",
                            options = skipOptions,
                            selected = prefs.doubleTapSkipSeconds,
                            label = { "$it seconds" },
                            onSelect = { viewModel.setDoubleTapSkipSeconds(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingSwitchRow(
                    title = "Keep screen on",
                    subtitle = "Prevent display timeout during playback",
                    checked = prefs.keepScreenOn,
                    onCheckedChange = { viewModel.setKeepScreenOn(it) }
                )
                SettingItemRow("Orientation mode", prefs.orientationMode.label) {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Orientation mode",
                            options = OrientationMode.entries,
                            selected = prefs.orientationMode,
                            label = { it.label },
                            onSelect = { viewModel.setOrientationMode(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingSwitchRow(
                    title = "Auto-play next",
                    subtitle = "Automatically advance through the playlist",
                    checked = prefs.autoPlayNext,
                    onCheckedChange = { viewModel.setAutoPlayNext(it) }
                )
            }

            SettingsCategory.SUBTITLES -> {
                SettingSwitchRow(
                    title = "Auto-load matching .srt",
                    subtitle = "Load sibling subtitle files with the same name",
                    checked = prefs.autoLoadSrt,
                    onCheckedChange = { viewModel.setAutoLoadSrt(it) }
                )
                SettingItemRow("Text size", prefs.subtitleSize.label) {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Subtitle text size",
                            options = SubtitleSizePreset.entries,
                            selected = prefs.subtitleSize,
                            label = { it.label },
                            onSelect = { viewModel.setSubtitleSize(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingItemRow("Text colour", prefs.subtitleColor.label) {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Subtitle text colour",
                            options = SubtitleColorPreset.entries,
                            selected = prefs.subtitleColor,
                            label = { it.label },
                            onSelect = { viewModel.setSubtitleColor(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingItemRow("Background", prefs.subtitleBackground.label) {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Subtitle background",
                            options = SubtitleBgPreset.entries,
                            selected = prefs.subtitleBackground,
                            label = { it.label },
                            onSelect = { viewModel.setSubtitleBackground(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                val delayPresets = listOf(-5000, -2000, -1000, -500, 0, 500, 1000, 2000, 5000)
                SettingItemRow(
                    "Default delay",
                    if (prefs.defaultSubtitleDelayMs == 0) "0 ms" else "${prefs.defaultSubtitleDelayMs} ms"
                ) {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Default subtitle delay",
                            options = delayPresets,
                            selected = delayPresets.minByOrNull { kotlin.math.abs(it - prefs.defaultSubtitleDelayMs) } ?: 0,
                            label = { if (it == 0) "0 ms (none)" else "$it ms" },
                            onSelect = { viewModel.setDefaultSubtitleDelayMs(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
            }

            SettingsCategory.AUDIO -> {
                val langOptions = listOf(
                    "" to "Device default",
                    "en" to "English (en)",
                    "es" to "Spanish (es)",
                    "fr" to "French (fr)",
                    "de" to "German (de)",
                    "hi" to "Hindi (hi)",
                    "ja" to "Japanese (ja)",
                    "ko" to "Korean (ko)",
                    "zh" to "Chinese (zh)"
                )
                val curLangLabel = langOptions.firstOrNull { it.first == prefs.defaultAudioLanguage }?.second
                    ?: prefs.defaultAudioLanguage.ifBlank { "Device default" }
                SettingItemRow("Default audio language", curLangLabel) {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Default audio language",
                            options = langOptions,
                            selected = langOptions.firstOrNull { it.first == prefs.defaultAudioLanguage } ?: langOptions.first(),
                            label = { it.second },
                            onSelect = { viewModel.setDefaultAudioLanguage(it.first); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                val boostLimits = listOf(100, 125, 150, 175, 200)
                SettingItemRow("Volume boost limit", "${prefs.volumeBoostLimitPercent}%") {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Volume boost limit",
                            options = boostLimits,
                            selected = prefs.volumeBoostLimitPercent,
                            label = { "$it%" },
                            onSelect = { viewModel.setVolumeBoostLimitPercent(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingSwitchRow(
                    title = "Audio-only mode default",
                    subtitle = "Start videos playing audio only",
                    checked = prefs.audioOnlyDefault,
                    onCheckedChange = { viewModel.setAudioOnlyDefault(it) }
                )
                SettingSwitchRow(
                    title = "Background play",
                    subtitle = "Keep audio playing when leaving the player",
                    checked = prefs.backgroundPlayEnabled,
                    onCheckedChange = { viewModel.setBackgroundPlayEnabled(it) }
                )
            }

            SettingsCategory.POPUP_PIP -> {
                SettingSwitchRow(
                    title = "Enable Picture-in-Picture",
                    subtitle = "Shrink video into system PiP window when pressing Home",
                    checked = prefs.pipEnabled,
                    onCheckedChange = { viewModel.setPipEnabled(it) }
                )
                SettingSwitchRow(
                    title = "Enable floating popup player",
                    subtitle = "Show floating draggable overlay player",
                    checked = prefs.popupPlayerEnabled,
                    onCheckedChange = { viewModel.setPopupPlayerEnabled(it) }
                )
                SettingItemRow("Popup size", "${prefs.popupSize.label} (${prefs.popupSize.widthDp}x${prefs.popupSize.heightDp}dp)") {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Popup player size",
                            options = PopupSizePreset.entries,
                            selected = prefs.popupSize,
                            label = { "${it.label} (${it.widthDp}x${it.heightDp}dp)" },
                            onSelect = { viewModel.setPopupSize(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingItemRow(
                    title = "Display over other apps permission",
                    subtitle = if (Settings.canDrawOverlays(context)) "Granted" else "Tap to allow overlay popup"
                ) {
                    runCatching {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    }
                }
            }

            SettingsCategory.SLIDESHOW -> {
                val intervals = listOf(2, 3, 5, 8, 10, 15, 20, 30)
                SettingItemRow("Slideshow interval", "${prefs.slideshowIntervalSeconds} seconds") {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Slideshow interval",
                            options = intervals,
                            selected = prefs.slideshowIntervalSeconds,
                            label = { "$it seconds" },
                            onSelect = { viewModel.setSlideshowIntervalSeconds(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingItemRow("Transition effect", prefs.slideshowTransition.label) {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Transition effect",
                            options = SlideshowTransition.entries,
                            selected = prefs.slideshowTransition,
                            label = { it.label },
                            onSelect = { viewModel.setSlideshowTransition(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingSwitchRow(
                    title = "Shuffle by default",
                    subtitle = "Randomize photo slideshow order",
                    checked = prefs.slideshowShuffle,
                    onCheckedChange = { viewModel.setSlideshowShuffle(it) }
                )
                SettingSwitchRow(
                    title = "Repeat by default",
                    subtitle = "Loop slideshow continuously",
                    checked = prefs.slideshowRepeat,
                    onCheckedChange = { viewModel.setSlideshowRepeat(it) }
                )
                SettingSwitchRow(
                    title = "Background music default",
                    subtitle = "Play background audio during slideshows",
                    checked = prefs.slideshowMusicEnabled,
                    onCheckedChange = { viewModel.setSlideshowMusicEnabled(it) }
                )
            }

            SettingsCategory.LIBRARY -> {
                val hiddenCount = prefs.hiddenFolders.size
                SettingItemRow(
                    title = "Folders to include or hide",
                    subtitle = if (hiddenCount == 0) "All ${uiState.allScannedFolders.size} folders visible" else "$hiddenCount folder(s) hidden"
                ) {
                    pickerDialog = {
                        FolderVisibilityDialog(
                            folders = uiState.allScannedFolders.map { it.bucketId to it.name },
                            hiddenFolders = prefs.hiddenFolders,
                            onToggle = { viewModel.toggleFolderHidden(it) },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingSwitchRow(
                    title = "Show hidden files",
                    subtitle = "Include files and folders starting with '.'",
                    checked = prefs.showHiddenFiles,
                    onCheckedChange = { viewModel.setShowHiddenFiles(it) }
                )
                SettingSwitchRow(
                    title = "Rescan on app start",
                    subtitle = "Automatically refresh MediaStore when vidPlay opens",
                    checked = prefs.rescanOnStart,
                    onCheckedChange = { viewModel.setRescanOnStart(it) }
                )
                SettingItemRow("Thumbnail quality", prefs.thumbnailQuality.label) {
                    pickerDialog = {
                        OptionPickerDialog(
                            title = "Thumbnail quality",
                            options = ThumbnailQuality.entries,
                            selected = prefs.thumbnailQuality,
                            label = { it.label },
                            onSelect = { viewModel.setThumbnailQuality(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
            }

            SettingsCategory.PRIVACY -> {
                val hasPin = !prefs.privatePinHash.isNullOrBlank()
                SettingItemRow(
                    title = if (hasPin) "Change Private Folder PIN" else "Set Private Folder PIN",
                    subtitle = if (hasPin) "PIN is currently enabled" else "Tap to protect private files"
                ) {
                    pickerDialog = {
                        ChangePinDialog(
                            onSave = { newPin ->
                                viewModel.setupVaultPin(newPin)
                                pickerDialog = null
                            },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                if (hasPin) {
                    SettingItemRow("Remove PIN", "Disable PIN lock for Private Folder") {
                        pickerDialog = {
                            ConfirmDialog(
                                title = "Remove PIN?",
                                message = "Anyone with access to this device will be able to open the Private Folder.",
                                confirmLabel = "Remove",
                                onConfirm = { viewModel.removeVaultPin(); pickerDialog = null },
                                onDismiss = { pickerDialog = null }
                            )
                        }
                    }
                }
                SettingSwitchRow(
                    title = "Hide private folder from library",
                    subtitle = "Keep private vault items out of main library views",
                    checked = prefs.hidePrivateFromLibrary,
                    onCheckedChange = { viewModel.setHidePrivateFromLibrary(it) }
                )
                SettingSwitchRow(
                    title = "Block screenshots (FLAG_SECURE)",
                    subtitle = "Prevent screenshots & screen recording on private screens",
                    checked = prefs.flagSecurePrivate,
                    onCheckedChange = { viewModel.setFlagSecurePrivate(it) }
                )
                SettingItemRow(
                    title = "Clear history",
                    subtitle = "Clear resume positions and saved network stream URLs"
                ) {
                    pickerDialog = {
                        ConfirmDialog(
                            title = "Clear history?",
                            message = "This removes all saved video resume positions and network stream history.",
                            confirmLabel = "Clear",
                            onConfirm = { viewModel.clearAllHistory(); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
            }

            SettingsCategory.STORAGE -> {
                SettingItemRow(
                    title = "Thumbnail cache size",
                    subtitle = FormatUtils.formatFileSize(uiState.thumbnailCacheBytes)
                ) {
                    viewModel.refreshThumbnailCacheSize()
                }
                SettingItemRow(
                    title = "Clear thumbnail cache",
                    subtitle = "Free up space used by cached video thumbnails"
                ) {
                    viewModel.clearThumbnailCache()
                }
                SettingItemRow("Screenshots folder", prefs.screenshotFolder) {
                    pickerDialog = {
                        FolderPathDialog(
                            title = "Screenshots save folder",
                            current = prefs.screenshotFolder,
                            onSave = { viewModel.setScreenshotFolder(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingItemRow("Trimmed videos folder", prefs.trimmedFolder) {
                    pickerDialog = {
                        FolderPathDialog(
                            title = "Trimmed videos save folder",
                            current = prefs.trimmedFolder,
                            onSave = { viewModel.setTrimmedFolder(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
                SettingItemRow("MP3 conversions folder", prefs.mp3Folder) {
                    pickerDialog = {
                        FolderPathDialog(
                            title = "MP3 conversions save folder",
                            current = prefs.mp3Folder,
                            onSave = { viewModel.setMp3Folder(it); pickerDialog = null },
                            onDismiss = { pickerDialog = null }
                        )
                    }
                }
            }

            SettingsCategory.ANDROID_TV -> {
                TvHelpRow("D-Pad Up / Down / Left / Right", "Move focus across rows, tabs, menus, and settings")
                TvHelpRow("OK / Enter / D-Pad Center", "Play selected video or open focused folder/setting")
                TvHelpRow("Menu key (or Long-press OK)", "Open the row options menu or multi-select")
                TvHelpRow("Back", "Close menus, return to folders list, or exit player")
                TvHelpRow("Player: D-Pad Left / Right", "Seek backward or forward by double-tap skip duration")
                TvHelpRow("Player: D-Pad Up / Down", "Show controls / adjust volume")
                TvHelpRow("Player: Play / Pause / Center", "Toggle playback pause and resume")
                TvHelpRow("Player: Fast Forward / Rewind", "Skip ahead or back 10 seconds")
                TvHelpRow("Player: Next / Previous Track", "Jump to next or previous item in playlist")
            }

            SettingsCategory.ABOUT -> {
                SettingItemRow("App name", "vidPlay") {}
                SettingItemRow("Version", "1.0.0") {}
                SettingItemRow("License", "GPL-3.0") { onShowFullAbout() }
                SettingItemRow("libVLC credit & license", "VideoLAN libVLC (LGPL v2.1+)") { onShowFullAbout() }
                SettingItemRow(
                    "Trademark note",
                    "Not affiliated with VideoLAN. VLC and libVLC are trademarks of VideoLAN."
                ) { onShowFullAbout() }
                SettingItemRow("Source repository", SOURCE_REPO_URL) {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SOURCE_REPO_URL)))
                    }
                }
            }
        }
    }

    pickerDialog?.invoke()
}

@Composable
private fun SettingItemRow(
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun SettingSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChangeFinished: (Float) -> Unit
) {
    var localVal by remember(value) { mutableFloatStateOf(value) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(text = valueLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = localVal,
            onValueChange = { localVal = (it * 10f).roundToInt() / 10f },
            onValueChangeFinished = { onValueChangeFinished(localVal) },
            valueRange = range
        )
    }
    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun TvHelpRow(keyName: String, actionDesc: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = keyName,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = actionDesc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun <T> OptionPickerDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusHighlight()
                            .clickable { onSelect(option) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = option == selected, onClick = { onSelect(option) })
                        Spacer(Modifier.width(8.dp))
                        Text(label(option), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun FolderVisibilityDialog(
    folders: List<Pair<String, String>>,
    hiddenFolders: Set<String>,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Include or hide folders") },
        text = {
            if (folders.isEmpty()) {
                Text("No scanned video folders yet.")
            } else {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    folders.forEach { (bucketId, name) ->
                        val visible = !hiddenFolders.contains(bucketId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusHighlight()
                                .clickable { onToggle(bucketId) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = visible, onCheckedChange = { onToggle(bucketId) })
                            Spacer(Modifier.width(8.dp))
                            Text(name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun ChangePinDialog(
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Set Private Folder PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                    label = { Text("New PIN (4–6 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirm = it },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    pin.length < 4 -> error = "PIN must be at least 4 digits."
                    pin != confirm -> error = "PINs do not match."
                    else -> onSave(pin)
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun FolderPathDialog(
    title: String,
    current: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var path by remember(current) { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Relative to shared storage (e.g. Pictures/vidPlay, Movies/Clips):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(path) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
