package com.python.vidplay.ui.library

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.python.vidplay.R
import com.python.vidplay.data.local.PlaybackProgressEntity
import com.python.vidplay.data.local.PlaylistItemEntity
import com.python.vidplay.data.model.LibraryTab
import com.python.vidplay.data.model.MediaFolder
import com.python.vidplay.data.model.MediaItem
import com.python.vidplay.data.model.RepeatMode
import com.python.vidplay.data.model.SleepTimerMode
import com.python.vidplay.data.model.SortOption
import com.python.vidplay.data.model.ViewMode
import com.python.vidplay.data.repository.DetailedMediaInfo
import com.python.vidplay.media.Mp3ExportUiState
import com.python.vidplay.media.TrimUiState
import com.python.vidplay.player.EqualizerState
import com.python.vidplay.player.PlaybackUiState
import com.python.vidplay.ui.media.AddToPlaylistSheet
import com.python.vidplay.ui.media.ConvertToMp3Sheet
import com.python.vidplay.ui.media.DeleteMediaDialog
import com.python.vidplay.ui.media.MoveToVaultConfirmDialog
import com.python.vidplay.ui.media.RenameMediaDialog
import com.python.vidplay.ui.media.VideoTrimSheet
import com.python.vidplay.ui.player.EqualizerAndBoostSheet
import com.python.vidplay.ui.player.SleepTimerSheet
import com.python.vidplay.ui.theme.AppIcons
import com.python.vidplay.ui.theme.tvFocusHighlight
import com.python.vidplay.util.FormatUtils

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    playbackState: PlaybackUiState,
    trimState: TrimUiState,
    mp3State: Mp3ExportUiState,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenFolder: (String) -> Unit,
    onCloseFolder: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onClosePlaylist: () -> Unit,
    onOpenFavorites: () -> Unit,
    onCloseFavorites: () -> Unit,
    onCreatePlaylist: (String, List<MediaItem>) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onAddToPlaylist: (Long, String, List<MediaItem>) -> Unit,
    onRemovePlaylistItem: (Long, Long) -> Unit,
    onMovePlaylistItem: (List<PlaylistItemEntity>, Int, Int, Long) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionSelect: (SortOption) -> Unit,
    onRefresh: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onOpenPrivateVault: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPlayItem: (List<MediaItem>, Int) -> Unit,
    onPlayAudioOnly: (List<MediaItem>, Int) -> Unit,
    onPlayItemsImmediate: (List<MediaItem>, Int, Boolean, RepeatMode) -> Unit,
    onPlayOutputUri: (String, Boolean, String) -> Unit,
    onResolveResume: (Boolean) -> Unit,
    onDismissResume: () -> Unit,
    onPlayNetworkStream: (String) -> Boolean,
    onDeleteStreamHistory: (String) -> Unit,
    onClearStreamHistory: () -> Unit,
    onRenameMedia: (MediaItem, String) -> Unit,
    onDeleteMedia: (MediaItem) -> Unit,
    onMoveToVault: (MediaItem) -> Unit,
    onBuildShareIntent: (MediaItem) -> Intent?,
    onBuildBatchShareIntent: (List<MediaItem>) -> Intent?,
    onInspectMediaInfo: suspend (MediaItem) -> DetailedMediaInfo,
    onStartTrim: (MediaItem, Long, Long) -> Unit,
    onCancelTrim: () -> Unit,
    onResetTrim: () -> Unit,
    onStartMp3Convert: (MediaItem, Int) -> Unit,
    onCancelMp3Convert: () -> Unit,
    onResetMp3Convert: () -> Unit,
    onSetVolumeBoost: (Int) -> Unit,
    onToggleEqualizer: (Boolean) -> Unit,
    onSelectEqPreset: (Int) -> Unit,
    onChangeEqPreAmp: (Float) -> Unit,
    onChangeEqBand: (Int, Float) -> Unit,
    onSetSleepTimer: (SleepTimerMode, Int) -> Unit,
    onClearStatusMessage: () -> Unit,
    onOpenActivePlayer: () -> Unit,
    onToggleMiniPlayPause: () -> Unit,
    onStopMiniPlayer: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val searchFocusRequester = remember { FocusRequester() }

    var showSortMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showStreamSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    var addToPlaylistTargets by remember { mutableStateOf<List<MediaItem>?>(null) }
    var renameTarget by remember { mutableStateOf<MediaItem?>(null) }
    var deleteTarget by remember { mutableStateOf<MediaItem?>(null) }
    var batchDeleteTargets by remember { mutableStateOf<List<MediaItem>?>(null) }
    var moveVaultTarget by remember { mutableStateOf<MediaItem?>(null) }
    var infoTarget by remember { mutableStateOf<MediaItem?>(null) }
    var trimTarget by remember { mutableStateOf<MediaItem?>(null) }
    var mp3Target by remember { mutableStateOf<MediaItem?>(null) }

    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectionMode = selectedKeys.isNotEmpty()

    val activeVideoItems = remember(uiState.selectedFolderBucketId, uiState.folderVideos, uiState.videos) {
        if (uiState.selectedFolderBucketId != null) uiState.folderVideos else uiState.videos
    }

    // Clear selection when changing sections/folders or when items disappear
    LaunchedEffect(uiState.selectedTab, uiState.selectedFolderBucketId) {
        selectedKeys = emptySet()
    }
    LaunchedEffect(activeVideoItems) {
        if (selectedKeys.isNotEmpty()) {
            val valid = activeVideoItems.map { it.uriString }.toSet()
            selectedKeys = selectedKeys.intersect(valid)
        }
    }

    LaunchedEffect(uiState.isSearchVisible) {
        if (uiState.isSearchVisible) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearStatusMessage()
    }

    if (selectionMode) {
        BackHandler { selectedKeys = emptySet() }
    } else if (uiState.isSearchVisible) {
        BackHandler { onToggleSearch() }
    } else if (uiState.selectedFolderBucketId != null) {
        BackHandler { onCloseFolder() }
    }

    val topBarTitle = when {
        uiState.selectedFolderBucketId != null -> uiState.selectedFolderName ?: "Folder"
        uiState.viewingFavorites -> "Favourites"
        uiState.selectedPlaylistId != null -> uiState.selectedPlaylistName ?: "Playlist"
        else -> when (uiState.selectedTab) {
            LibraryTab.VIDEOS -> "Movies"
            LibraryTab.FOLDERS -> "Folders"
            LibraryTab.AUDIO -> "Audio"
            LibraryTab.PLAYLISTS -> "Playlists"
        }
    }

    val toggleSelection: (MediaItem) -> Unit = { item ->
        selectedKeys = if (selectedKeys.contains(item.uriString)) {
            selectedKeys - item.uriString
        } else {
            selectedKeys + item.uriString
        }
    }

    val selectedItems = remember(activeVideoItems, selectedKeys) {
        activeVideoItems.filter { selectedKeys.contains(it.uriString) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .statusBarsPadding()
            ) {
                if (selectionMode) {
                    // Multi-select contextual top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { selectedKeys = emptySet() },
                            modifier = Modifier
                                .tvFocusHighlight(CircleShape)
                                .testTag("selection_close_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Exit selection")
                        }
                        Text(
                            text = "${selectedKeys.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                selectedKeys = if (selectedKeys.size == activeVideoItems.size) {
                                    emptySet()
                                } else {
                                    activeVideoItems.map { it.uriString }.toSet()
                                }
                            },
                            modifier = Modifier
                                .tvFocusHighlight(CircleShape)
                                .testTag("selection_select_all_button")
                        ) {
                            Icon(AppIcons.SelectAll, contentDescription = "Select all")
                        }
                        IconButton(
                            onClick = {
                                if (selectedItems.isNotEmpty()) {
                                    addToPlaylistTargets = selectedItems
                                }
                            },
                            modifier = Modifier
                                .tvFocusHighlight(CircleShape)
                                .testTag("selection_playlist_button")
                        ) {
                            Icon(AppIcons.PlaylistAdd, contentDescription = "Add selected to playlist")
                        }
                        IconButton(
                            onClick = {
                                onBuildBatchShareIntent(selectedItems)?.let {
                                    context.startActivity(it)
                                }
                            },
                            modifier = Modifier
                                .tvFocusHighlight(CircleShape)
                                .testTag("selection_share_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share selected")
                        }
                        IconButton(
                            onClick = {
                                if (selectedItems.isNotEmpty()) {
                                    batchDeleteTargets = selectedItems
                                }
                            },
                            modifier = Modifier
                                .tvFocusHighlight(CircleShape)
                                .testTag("selection_delete_button")
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete selected",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                } else if (uiState.isSearchVisible) {
                    // Inline search field directly in the top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onToggleSearch,
                            modifier = Modifier
                                .tvFocusHighlight(CircleShape)
                                .testTag("search_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Close search"
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (uiState.searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = uiState.searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocusRequester)
                                    .testTag("search_input")
                            )
                        }
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier
                                    .tvFocusHighlight(CircleShape)
                                    .testTag("search_clear_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    }
                } else {
                    // Clean Movies-style top bar: left title, right Search / Sort / 3-dot overflow
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(start = if (uiState.selectedFolderBucketId != null) 4.dp else 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.selectedFolderBucketId != null) {
                            IconButton(
                                onClick = onCloseFolder,
                                modifier = Modifier
                                    .tvFocusHighlight(CircleShape)
                                    .testTag("folder_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to folders"
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                        }

                        Text(
                            text = topBarTitle,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 20.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        IconButton(
                            onClick = onToggleSearch,
                            modifier = Modifier
                                .tvFocusHighlight(CircleShape)
                                .testTag("search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier
                                    .tvFocusHighlight(CircleShape)
                                    .testTag("sort_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.Sort,
                                    contentDescription = "Sort",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                SortOption.entries.forEach { option ->
                                    val isCurrent = option == uiState.sortOption
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isCurrent) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        trailingIcon = {
                                            if (isCurrent) {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        },
                                        onClick = {
                                            onSortOptionSelect(option)
                                            showSortMenu = false
                                        },
                                        modifier = Modifier.tvFocusHighlight()
                                    )
                                }
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier
                                    .tvFocusHighlight(CircleShape)
                                    .testTag("overflow_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Menu",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            // Exact 10-item order requested by spec
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                OverflowMenuItem(Icons.Rounded.Refresh, "Refresh") {
                                    showOverflowMenu = false
                                    onRefresh()
                                }
                                OverflowMenuItem(AppIcons.FolderOpen, "Open file") {
                                    showOverflowMenu = false
                                    onOpenFilePicker()
                                }
                                OverflowMenuItem(AppIcons.Public, "Network stream") {
                                    showOverflowMenu = false
                                    showStreamSheet = true
                                }
                                OverflowMenuItem(AppIcons.PlaylistPlay, "Playlists") {
                                    showOverflowMenu = false
                                    onSelectTab(LibraryTab.PLAYLISTS)
                                }
                                OverflowMenuItem(Icons.Rounded.Favorite, "Favourites") {
                                    showOverflowMenu = false
                                    onOpenFavorites()
                                }
                                OverflowMenuItem(Icons.Rounded.Lock, "Private folder (PIN)") {
                                    showOverflowMenu = false
                                    onOpenPrivateVault()
                                }
                                OverflowMenuItem(AppIcons.Equalizer, "Equalizer and volume boost") {
                                    showOverflowMenu = false
                                    showEqualizerSheet = true
                                }
                                OverflowMenuItem(AppIcons.Bedtime, "Sleep timer") {
                                    showOverflowMenu = false
                                    showSleepTimerSheet = true
                                }
                                OverflowMenuItem(Icons.Rounded.Settings, "Settings") {
                                    showOverflowMenu = false
                                    onOpenSettings()
                                }
                                OverflowMenuItem(Icons.Rounded.Info, "About") {
                                    showOverflowMenu = false
                                    showAboutDialog = true
                                }
                            }
                        }
                    }
                }

                // Slim section tabs when at top level (keeps Videos/Folders/Audio/Playlists 1-tap away)
                AnimatedVisibility(visible = uiState.selectedFolderBucketId == null && !selectionMode) {
                    SlimLibraryTabs(
                        selectedTab = uiState.selectedTab,
                        onSelectTab = onSelectTab
                    )
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
        },
        bottomBar = {
            if (playbackState.hasActiveSession && playbackState.currentItem != null) {
                MiniPlayerBar(
                    playbackState = playbackState,
                    onClick = onOpenActivePlayer,
                    onTogglePlayPause = onToggleMiniPlayPause,
                    onStop = onStopMiniPlayer
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!uiState.hasStoragePermission && uiState.selectedTab != LibraryTab.PLAYLISTS &&
                uiState.videos.isEmpty() && uiState.audioTracks.isEmpty()
            ) {
                PermissionDeniedState(
                    permanentlyDenied = uiState.permissionPermanentlyDenied,
                    onGrantClick = onRequestPermission,
                    onSettingsClick = onOpenAppSettings,
                    onOpenFilePicker = onOpenFilePicker
                )
            } else {
                PullToRefreshBox(
                    isRefreshing = uiState.isScanning,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize()
                ) {
                    when {
                        uiState.isScanning && uiState.videos.isEmpty() && uiState.audioTracks.isEmpty() &&
                            uiState.selectedTab != LibraryTab.PLAYLISTS -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = "Scanning device media…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        uiState.selectedFolderBucketId != null -> {
                            VideoCollectionContent(
                                items = uiState.folderVideos,
                                progressMap = uiState.progressMap,
                                favoriteKeys = uiState.favoriteKeys,
                                selectedKeys = selectedKeys,
                                selectionMode = selectionMode,
                                viewMode = uiState.preferences.viewMode,
                                emptyTitle = "No videos in this folder",
                                emptySubtitle = "Try another folder or open a file directly.",
                                onOpenFilePicker = onOpenFilePicker,
                                onPlay = { idx -> onPlayItem(uiState.folderVideos, idx) },
                                onPlayAudioOnly = { idx -> onPlayAudioOnly(uiState.folderVideos, idx) },
                                onToggleSelect = toggleSelection,
                                onAddToPlaylist = { addToPlaylistTargets = listOf(it) },
                                onToggleFavorite = onToggleFavorite,
                                onMoveToPrivate = { moveVaultTarget = it },
                                onShare = { item ->
                                    onBuildShareIntent(item)?.let { context.startActivity(it) }
                                },
                                onRename = { renameTarget = it },
                                onDelete = { deleteTarget = it },
                                onInfo = { infoTarget = it },
                                onTrim = { item ->
                                    onResetTrim()
                                    trimTarget = item
                                },
                                onConvertMp3 = { item ->
                                    onResetMp3Convert()
                                    mp3Target = item
                                }
                            )
                        }

                        uiState.selectedTab == LibraryTab.VIDEOS -> {
                            VideoCollectionContent(
                                items = uiState.videos,
                                progressMap = uiState.progressMap,
                                favoriteKeys = uiState.favoriteKeys,
                                selectedKeys = selectedKeys,
                                selectionMode = selectionMode,
                                viewMode = uiState.preferences.viewMode,
                                emptyTitle = if (uiState.searchQuery.isNotBlank()) "No matching videos" else "No videos found",
                                emptySubtitle = if (uiState.searchQuery.isNotBlank()) {
                                    "Try a different search term."
                                } else {
                                    "Pull down to refresh or tap Open file to play any MKV, AVI, MP4 or stream."
                                },
                                onOpenFilePicker = onOpenFilePicker,
                                onPlay = { idx -> onPlayItem(uiState.videos, idx) },
                                onPlayAudioOnly = { idx -> onPlayAudioOnly(uiState.videos, idx) },
                                onToggleSelect = toggleSelection,
                                onAddToPlaylist = { addToPlaylistTargets = listOf(it) },
                                onToggleFavorite = onToggleFavorite,
                                onMoveToPrivate = { moveVaultTarget = it },
                                onShare = { item ->
                                    onBuildShareIntent(item)?.let { context.startActivity(it) }
                                },
                                onRename = { renameTarget = it },
                                onDelete = { deleteTarget = it },
                                onInfo = { infoTarget = it },
                                onTrim = { item ->
                                    onResetTrim()
                                    trimTarget = item
                                },
                                onConvertMp3 = { item ->
                                    onResetMp3Convert()
                                    mp3Target = item
                                }
                            )
                        }

                        uiState.selectedTab == LibraryTab.FOLDERS -> {
                            FoldersCollectionContent(
                                folders = uiState.folders,
                                onOpenFolder = onOpenFolder,
                                onOpenFilePicker = onOpenFilePicker
                            )
                        }

                        uiState.selectedTab == LibraryTab.AUDIO -> {
                            AudioCollectionContent(
                                items = uiState.audioTracks,
                                favoriteKeys = uiState.favoriteKeys,
                                onPlay = { idx -> onPlayItem(uiState.audioTracks, idx) },
                                onAddToPlaylist = { addToPlaylistTargets = listOf(it) },
                                onToggleFavorite = onToggleFavorite,
                                onMoveToPrivate = { moveVaultTarget = it },
                                onShare = { item ->
                                    onBuildShareIntent(item)?.let { context.startActivity(it) }
                                },
                                onRename = { renameTarget = it },
                                onDelete = { deleteTarget = it },
                                onInfo = { infoTarget = it },
                                onConvertMp3 = { item ->
                                    onResetMp3Convert()
                                    mp3Target = item
                                },
                                onOpenFilePicker = onOpenFilePicker
                            )
                        }

                        uiState.selectedTab == LibraryTab.PLAYLISTS -> {
                            PlaylistsTabContent(
                                favorites = uiState.favorites,
                                playlists = uiState.playlists,
                                selectedPlaylistId = uiState.selectedPlaylistId,
                                selectedPlaylistName = uiState.selectedPlaylistName,
                                selectedPlaylistItems = uiState.selectedPlaylistItems,
                                viewingFavorites = uiState.viewingFavorites,
                                onOpenFavorites = onOpenFavorites,
                                onCloseFavorites = onCloseFavorites,
                                onOpenPlaylist = onOpenPlaylist,
                                onClosePlaylist = onClosePlaylist,
                                onCreatePlaylist = { name -> onCreatePlaylist(name, emptyList()) },
                                onRenamePlaylist = onRenamePlaylist,
                                onDeletePlaylist = onDeletePlaylist,
                                onRemovePlaylistItem = onRemovePlaylistItem,
                                onMovePlaylistItem = onMovePlaylistItem,
                                onToggleFavorite = onToggleFavorite,
                                onPlayItems = onPlayItemsImmediate
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialogs & Sheets
    if (showStreamSheet) {
        StreamUrlSheet(
            history = uiState.streamHistory,
            onDismiss = { showStreamSheet = false },
            onPlayUrl = onPlayNetworkStream,
            onDeleteHistoryItem = onDeleteStreamHistory,
            onClearHistory = onClearStreamHistory
        )
    }

    if (showEqualizerSheet) {
        val effectiveEq = if (playbackState.equalizer.bandFrequenciesHz.isNotEmpty()) {
            playbackState.equalizer
        } else {
            EqualizerState(
                enabled = uiState.preferences.eqEnabled,
                presetIndex = uiState.preferences.eqPresetIndex,
                preAmpDb = uiState.preferences.eqPreAmp,
                bandLevelsDb = uiState.preferences.eqBands
            )
        }
        val effectiveBoost = if (playbackState.hasActiveSession) {
            playbackState.volumeBoostPercent
        } else {
            uiState.preferences.volumeBoostPercent
        }
        EqualizerAndBoostSheet(
            equalizer = effectiveEq,
            volumeBoostPercent = effectiveBoost,
            volumeBoostLimitPercent = uiState.preferences.volumeBoostLimitPercent,
            onSetVolumeBoost = onSetVolumeBoost,
            onToggleEqualizer = onToggleEqualizer,
            onSelectPreset = onSelectEqPreset,
            onChangePreAmp = onChangeEqPreAmp,
            onChangeBand = onChangeEqBand,
            onDismiss = { showEqualizerSheet = false }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            currentMode = playbackState.sleepTimerMode,
            remainingMs = playbackState.sleepTimerRemainingMs,
            onSelectSleepTimer = onSetSleepTimer,
            onDismiss = { showSleepTimerSheet = false }
        )
    }

    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }

    addToPlaylistTargets?.let { targets ->
        val subtitle = if (targets.size == 1) targets.first().title else "${targets.size} items selected"
        AddToPlaylistSheet(
            subtitleText = subtitle,
            playlists = uiState.playlists,
            onSelectPlaylist = { pid, pname ->
                onAddToPlaylist(pid, pname, targets)
                selectedKeys = emptySet()
            },
            onCreatePlaylistWithItem = { pname ->
                onCreatePlaylist(pname, targets)
                selectedKeys = emptySet()
            },
            onDismiss = { addToPlaylistTargets = null }
        )
    }

    renameTarget?.let { target ->
        RenameMediaDialog(
            item = target,
            onConfirm = { newBase ->
                onRenameMedia(target, newBase)
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }

    deleteTarget?.let { target ->
        DeleteMediaDialog(
            item = target,
            onConfirm = {
                onDeleteMedia(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    batchDeleteTargets?.let { targets ->
        AlertDialog(
            onDismissRequest = { batchDeleteTargets = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Delete ${targets.size} items?") },
            text = { Text("Selected files will be permanently deleted from your device.") },
            dismissButton = {
                TextButton(onClick = { batchDeleteTargets = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        targets.forEach { onDeleteMedia(it) }
                        batchDeleteTargets = null
                        selectedKeys = emptySet()
                    }
                ) { Text("Delete") }
            }
        )
    }

    moveVaultTarget?.let { target ->
        MoveToVaultConfirmDialog(
            item = target,
            onConfirm = {
                onMoveToVault(target)
                moveVaultTarget = null
            },
            onDismiss = { moveVaultTarget = null }
        )
    }

    infoTarget?.let { target ->
        MediaInfoDialog(
            item = target,
            inspectInfo = onInspectMediaInfo,
            onDismiss = { infoTarget = null },
            onTrim = if (!target.isAudio && !target.isNetworkStream) ({
                onResetTrim()
                trimTarget = target
            }) else null,
            onConvertMp3 = if (!target.isNetworkStream) ({
                onResetMp3Convert()
                mp3Target = target
            }) else null
        )
    }

    trimTarget?.let { target ->
        VideoTrimSheet(
            item = target,
            trimState = trimState,
            onStartTrim = { s, e -> onStartTrim(target, s, e) },
            onCancelTrim = onCancelTrim,
            onPlayOutput = { uri, title -> onPlayOutputUri(uri, false, title) },
            onDismiss = {
                onResetTrim()
                trimTarget = null
            }
        )
    }

    mp3Target?.let { target ->
        ConvertToMp3Sheet(
            item = target,
            exportState = mp3State,
            onStartConvert = { kbps -> onStartMp3Convert(target, kbps) },
            onCancelConvert = onCancelMp3Convert,
            onPlayOutput = { uri, title -> onPlayOutputUri(uri, true, title) },
            onDismiss = {
                onResetMp3Convert()
                mp3Target = null
            }
        )
    }

    uiState.pendingResumePrompt?.let { prompt ->
        val item = prompt.items[prompt.startIndex]
        AlertDialog(
            onDismissRequest = onDismissResume,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.resume_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val posText = FormatUtils.formatDuration(prompt.progress.positionMs)
                    val durText = if (prompt.progress.durationMs > 0L) {
                        " / ${FormatUtils.formatDuration(prompt.progress.durationMs)}"
                    } else ""
                    Text(
                        text = "Last watched at $posText$durText",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onResolveResume(false) },
                    modifier = Modifier
                        .tvFocusHighlight(RoundedCornerShape(20.dp))
                        .testTag("start_over_button")
                ) {
                    Text(stringResource(R.string.start_over_button))
                }
            },
            confirmButton = {
                Button(
                    onClick = { onResolveResume(true) },
                    modifier = Modifier
                        .tvFocusHighlight(RoundedCornerShape(20.dp))
                        .testTag("resume_button")
                ) {
                    Text(stringResource(R.string.resume_button))
                }
            }
        )
    }
}

@Composable
private fun OverflowMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        onClick = onClick,
        modifier = Modifier.tvFocusHighlight()
    )
}

@Composable
private fun SlimLibraryTabs(
    selectedTab: LibraryTab,
    onSelectTab: (LibraryTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LibraryTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .sizeIn(minWidth = 84.dp, minHeight = 48.dp)
                    .tvFocusHighlight()
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 16.dp)
                    .testTag("tab_${tab.name.lowercase()}")
            ) {
                Box(
                    modifier = Modifier.height(45.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(3.dp)
                        .background(
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerLow
                        )
                )
            }
        }
    }
}

@Composable
private fun VideoCollectionContent(
    items: List<MediaItem>,
    progressMap: Map<String, PlaybackProgressEntity>,
    favoriteKeys: Set<String>,
    selectedKeys: Set<String>,
    selectionMode: Boolean,
    viewMode: ViewMode,
    emptyTitle: String,
    emptySubtitle: String,
    onOpenFilePicker: () -> Unit,
    onPlay: (Int) -> Unit,
    onPlayAudioOnly: (Int) -> Unit,
    onToggleSelect: (MediaItem) -> Unit,
    onAddToPlaylist: (MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onMoveToPrivate: (MediaItem) -> Unit,
    onShare: (MediaItem) -> Unit,
    onRename: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
    onInfo: (MediaItem) -> Unit,
    onTrim: (MediaItem) -> Unit,
    onConvertMp3: (MediaItem) -> Unit
) {
    if (items.isEmpty()) {
        EmptyStateView(
            icon = AppIcons.Movie,
            title = emptyTitle,
            subtitle = emptySubtitle,
            actionLabel = stringResource(R.string.action_open_file),
            onAction = onOpenFilePicker
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        when {
            viewMode == ViewMode.GRID -> {
                val cols = if (maxWidth >= 900.dp) 4 else if (isWide) 3 else 2
                LazyVerticalGrid(
                    columns = GridCells.Fixed(cols),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(items, key = { _, it -> it.uriString }) { index, item ->
                        VideoGridTile(
                            item = item,
                            progress = progressMap[item.mediaKey],
                            isFavorite = favoriteKeys.contains(item.mediaKey),
                            isSelected = selectedKeys.contains(item.uriString),
                            selectionMode = selectionMode,
                            onClick = { if (selectionMode) onToggleSelect(item) else onPlay(index) },
                            onLongClick = { onToggleSelect(item) },
                            onPlayAudioOnly = { onPlayAudioOnly(index) },
                            onAddToPlaylist = { onAddToPlaylist(item) },
                            onToggleFavorite = { onToggleFavorite(item) },
                            onMoveToPrivate = { onMoveToPrivate(item) },
                            onShare = { onShare(item) },
                            onRename = { onRename(item) },
                            onDelete = { onDelete(item) },
                            onInfo = { onInfo(item) },
                            onTrim = { onTrim(item) },
                            onConvertMp3 = { onConvertMp3(item) }
                        )
                    }
                }
            }

            isWide -> {
                // Tablets / foldables / TV: two columns of dense rows
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(items, key = { _, it -> it.uriString }) { index, item ->
                        DenseVideoRow(
                            item = item,
                            progress = progressMap[item.mediaKey],
                            isFavorite = favoriteKeys.contains(item.mediaKey),
                            isSelected = selectedKeys.contains(item.uriString),
                            selectionMode = selectionMode,
                            onClick = { if (selectionMode) onToggleSelect(item) else onPlay(index) },
                            onLongClick = { onToggleSelect(item) },
                            onPlayAudioOnly = { onPlayAudioOnly(index) },
                            onAddToPlaylist = { onAddToPlaylist(item) },
                            onToggleFavorite = { onToggleFavorite(item) },
                            onMoveToPrivate = { onMoveToPrivate(item) },
                            onShare = { onShare(item) },
                            onRename = { onRename(item) },
                            onDelete = { onDelete(item) },
                            onInfo = { onInfo(item) },
                            onTrim = { onTrim(item) },
                            onConvertMp3 = { onConvertMp3(item) }
                        )
                    }
                }
            }

            else -> {
                val listState = rememberLazyListState()
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .lazyListScrollbar(listState)
                ) {
                    itemsIndexed(items, key = { _, it -> it.uriString }) { index, item ->
                        DenseVideoRow(
                            item = item,
                            progress = progressMap[item.mediaKey],
                            isFavorite = favoriteKeys.contains(item.mediaKey),
                            isSelected = selectedKeys.contains(item.uriString),
                            selectionMode = selectionMode,
                            onClick = { if (selectionMode) onToggleSelect(item) else onPlay(index) },
                            onLongClick = { onToggleSelect(item) },
                            onPlayAudioOnly = { onPlayAudioOnly(index) },
                            onAddToPlaylist = { onAddToPlaylist(item) },
                            onToggleFavorite = { onToggleFavorite(item) },
                            onMoveToPrivate = { onMoveToPrivate(item) },
                            onShare = { onShare(item) },
                            onRename = { onRename(item) },
                            onDelete = { onDelete(item) },
                            onInfo = { onInfo(item) },
                            onTrim = { onTrim(item) },
                            onConvertMp3 = { onConvertMp3(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FoldersCollectionContent(
    folders: List<MediaFolder>,
    onOpenFolder: (String) -> Unit,
    onOpenFilePicker: () -> Unit
) {
    if (folders.isEmpty()) {
        EmptyStateView(
            icon = AppIcons.Folder,
            title = "No video folders",
            subtitle = "Pull down to refresh or open a file directly.",
            actionLabel = stringResource(R.string.action_open_file),
            onAction = onOpenFilePicker
        )
        return
    }

    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = 16.dp),
        modifier = Modifier
            .fillMaxSize()
            .lazyListScrollbar(listState)
    ) {
        items(folders, key = { it.bucketId }) { folder ->
            DenseFolderRow(
                folder = folder,
                onClick = { onOpenFolder(folder.bucketId) }
            )
        }
    }
}

@Composable
private fun AudioCollectionContent(
    items: List<MediaItem>,
    favoriteKeys: Set<String>,
    onPlay: (Int) -> Unit,
    onAddToPlaylist: (MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onMoveToPrivate: (MediaItem) -> Unit,
    onShare: (MediaItem) -> Unit,
    onRename: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
    onInfo: (MediaItem) -> Unit,
    onConvertMp3: (MediaItem) -> Unit,
    onOpenFilePicker: () -> Unit
) {
    if (items.isEmpty()) {
        EmptyStateView(
            icon = AppIcons.MusicNote,
            title = "No audio tracks",
            subtitle = "Pull down to refresh or open an audio file.",
            actionLabel = stringResource(R.string.action_open_file),
            onAction = onOpenFilePicker
        )
        return
    }

    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = 16.dp),
        modifier = Modifier
            .fillMaxSize()
            .lazyListScrollbar(listState)
    ) {
        itemsIndexed(items, key = { _, it -> it.uriString }) { index, item ->
            DenseAudioRow(
                item = item,
                isFavorite = favoriteKeys.contains(item.mediaKey),
                onClick = { onPlay(index) },
                onAddToPlaylist = { onAddToPlaylist(item) },
                onToggleFavorite = { onToggleFavorite(item) },
                onMoveToPrivate = { onMoveToPrivate(item) },
                onShare = { onShare(item) },
                onRename = { onRename(item) },
                onDelete = { onDelete(item) },
                onInfo = { onInfo(item) },
                onConvertMp3 = { onConvertMp3(item) }
            )
        }
    }
}

@Composable
private fun PermissionDeniedState(
    permanentlyDenied: Boolean,
    onGrantClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onOpenFilePicker: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = AppIcons.VideoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.permission_rationale),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = if (permanentlyDenied) onSettingsClick else onGrantClick,
                modifier = Modifier
                    .tvFocusHighlight(RoundedCornerShape(24.dp))
                    .testTag("grant_permission_button")
            ) {
                Text(
                    if (permanentlyDenied) stringResource(R.string.permission_settings)
                    else stringResource(R.string.permission_grant)
                )
            }
            OutlinedButton(
                onClick = onOpenFilePicker,
                modifier = Modifier
                    .tvFocusHighlight(RoundedCornerShape(24.dp))
                    .testTag("open_file_button")
            ) {
                Text(stringResource(R.string.action_open_file))
            }
        }
    }
}

@Composable
private fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Text(text = title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onAction,
                modifier = Modifier
                    .tvFocusHighlight(RoundedCornerShape(24.dp))
                    .testTag("empty_action_button")
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun MiniPlayerBar(
    playbackState: PlaybackUiState,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit
) {
    val item = playbackState.currentItem ?: return
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .tvFocusHighlight()
            .clickable(onClick = onClick)
            .testTag("mini_player_bar")
    ) {
        Column {
            if (playbackState.durationMs > 0L) {
                LinearProgressIndicator(
                    progress = {
                        (playbackState.currentPositionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
                    },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(4.dp))
                ) {
                    MediaThumbnail(item = item, modifier = Modifier.fillMaxSize())
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${FormatUtils.formatDuration(playbackState.currentPositionMs)} • ${
                            if (playbackState.isPlaying) "Playing" else "Paused"
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .tvFocusHighlight(CircleShape)
                        .testTag("mini_player_play_pause")
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) AppIcons.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play"
                    )
                }
                IconButton(
                    onClick = onStop,
                    modifier = Modifier
                        .tvFocusHighlight(CircleShape)
                        .testTag("mini_player_stop")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Stop playback"
                    )
                }
            }
        }
    }
}
