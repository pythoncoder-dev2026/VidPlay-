package com.python.vidplay.ui.library

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.python.vidplay.R
import com.python.vidplay.data.local.PlaybackProgressEntity
import com.python.vidplay.data.local.PlaylistItemEntity
import com.python.vidplay.data.model.LibraryTab
import com.python.vidplay.data.model.MediaFolder
import com.python.vidplay.data.model.MediaItem
import com.python.vidplay.data.model.RepeatMode
import com.python.vidplay.data.model.SortOption
import com.python.vidplay.media.Mp3ExportUiState
import com.python.vidplay.media.TrimUiState
import com.python.vidplay.player.PlaybackUiState
import com.python.vidplay.ui.media.AddToPlaylistSheet
import com.python.vidplay.ui.media.ConvertToMp3Sheet
import com.python.vidplay.ui.media.DeleteMediaDialog
import com.python.vidplay.ui.media.MoveToVaultConfirmDialog
import com.python.vidplay.ui.media.RenameMediaDialog
import com.python.vidplay.ui.media.VideoTrimSheet
import com.python.vidplay.ui.theme.CyanElectric
import com.python.vidplay.ui.theme.ObsidianBg
import com.python.vidplay.ui.theme.ObsidianSurface
import com.python.vidplay.ui.theme.ObsidianSurfaceVariant
import com.python.vidplay.ui.theme.VioletGlow
import com.python.vidplay.util.FormatUtils

@OptIn(UnstableApi::class)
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
    onCreatePlaylist: (String, MediaItem?) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onAddToPlaylist: (Long, String, MediaItem) -> Unit,
    onRemovePlaylistItem: (Long, Long) -> Unit,
    onMovePlaylistItem: (List<PlaylistItemEntity>, Int, Int, Long) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionSelect: (SortOption) -> Unit,
    onRefresh: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onOpenPrivateVault: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPlayItem: (List<MediaItem>, Int) -> Unit,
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
    onStartTrim: (MediaItem, Long, Long) -> Unit,
    onCancelTrim: () -> Unit,
    onResetTrim: () -> Unit,
    onStartMp3Convert: (MediaItem, Int) -> Unit,
    onCancelMp3Convert: () -> Unit,
    onResetMp3Convert: () -> Unit,
    onClearStatusMessage: () -> Unit,
    onOpenActivePlayer: () -> Unit,
    onToggleMiniPlayPause: () -> Unit,
    onStopMiniPlayer: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showSortMenu by remember { mutableStateOf(false) }
    var showStreamSheet by remember { mutableStateOf(false) }

    var addToPlaylistTarget by remember { mutableStateOf<MediaItem?>(null) }
    var renameTarget by remember { mutableStateOf<MediaItem?>(null) }
    var deleteTarget by remember { mutableStateOf<MediaItem?>(null) }
    var moveVaultTarget by remember { mutableStateOf<MediaItem?>(null) }
    var trimTarget by remember { mutableStateOf<MediaItem?>(null) }
    var mp3Target by remember { mutableStateOf<MediaItem?>(null) }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearStatusMessage()
    }

    if (uiState.selectedFolderBucketId != null) {
        BackHandler { onCloseFolder() }
    }

    val mediaItemActions: (MediaItem) -> MediaCardCallbacks = { item ->
        MediaCardCallbacks(
            isFavorite = uiState.favoriteKeys.contains(item.mediaKey),
            onToggleFavorite = { onToggleFavorite(item) },
            onAddToPlaylist = { addToPlaylistTarget = item },
            onMoveToVault = { moveVaultTarget = item },
            onTrimVideo = if (!item.isAudio && !item.isNetworkStream) ({
                onResetTrim()
                trimTarget = item
            }) else null,
            onConvertToMp3 = if (!item.isNetworkStream) ({
                onResetMp3Convert()
                mp3Target = item
            }) else null,
            onShare = {
                onBuildShareIntent(item)?.let { shareIntent ->
                    context.startActivity(shareIntent)
                }
            },
            onRename = { renameTarget = item },
            onDelete = { deleteTarget = item }
        )
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(ObsidianSurface, ObsidianBg)
                        )
                    )
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.selectedFolderBucketId != null) {
                        IconButton(
                            onClick = onCloseFolder,
                            modifier = Modifier.testTag("folder_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to folders"
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.selectedFolderName ?: "Folder",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${uiState.folderVideos.size} items",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.logo),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                text = stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenPrivateVault,
                        modifier = Modifier.testTag("vault_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Private Folder",
                            tint = CyanElectric
                        )
                    }

                    IconButton(
                        onClick = onToggleSearch,
                        modifier = Modifier.testTag("search_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isSearchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search library"
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier.testTag("sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort media"
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    trailingIcon = {
                                        if (option == uiState.sortOption) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = CyanElectric)
                                        }
                                    },
                                    onClick = {
                                        onSortOptionSelect(option)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { showStreamSheet = true },
                        modifier = Modifier.testTag("stream_url_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = stringResource(R.string.action_stream_url),
                            tint = CyanElectric
                        )
                    }

                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("refresh_library_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Rescan media library"
                        )
                    }
                }

                AnimatedVisibility(visible = uiState.isSearchVisible) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 10.dp)
                            .testTag("search_input")
                    )
                }

                if (uiState.selectedFolderBucketId == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = onOpenFilePicker,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_file_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_open_file),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { showStreamSheet = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_stream_button")
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_stream_url),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    LibraryTabBar(
                        selectedTab = uiState.selectedTab,
                        videoCount = uiState.totalVideoCount,
                        folderCount = uiState.totalFolderCount,
                        audioCount = uiState.totalAudioCount,
                        playlistCount = uiState.totalPlaylistCount,
                        onSelectTab = onSelectTab,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 10.dp)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!uiState.hasStoragePermission) {
                PermissionCard(
                    permanentlyDenied = uiState.permissionPermanentlyDenied,
                    onGrantClick = onRequestPermission,
                    onSettingsClick = onOpenAppSettings,
                    modifier = Modifier.padding(16.dp)
                )
            }

            if (uiState.isScanning && uiState.videos.isEmpty() && uiState.audioTracks.isEmpty() && uiState.selectedTab != LibraryTab.PLAYLISTS) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = CyanElectric)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Scanning device media…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (uiState.selectedFolderBucketId != null) {
                VideoListGrid(
                    items = uiState.folderVideos,
                    progressMap = uiState.progressMap,
                    onPlayItem = onPlayItem,
                    callbacksFor = mediaItemActions,
                    onOpenFilePicker = onOpenFilePicker,
                    emptyTitle = "No videos in this folder",
                    emptySubtitle = "Try another folder or open a file directly."
                )
            } else {
                when (uiState.selectedTab) {
                    LibraryTab.VIDEOS -> {
                        VideoListGrid(
                            items = uiState.videos,
                            progressMap = uiState.progressMap,
                            onPlayItem = onPlayItem,
                            callbacksFor = mediaItemActions,
                            onOpenFilePicker = onOpenFilePicker,
                            emptyTitle = if (uiState.hasStoragePermission) "No videos found" else "Library waiting for access",
                            emptySubtitle = "Use \"Open file\" for MKV, AVI, FLV, WMV, TS, or grant media permission."
                        )
                    }
                    LibraryTab.FOLDERS -> {
                        FolderList(
                            folders = uiState.folders,
                            onOpenFolder = onOpenFolder,
                            onOpenFilePicker = onOpenFilePicker
                        )
                    }
                    LibraryTab.AUDIO -> {
                        AudioList(
                            items = uiState.audioTracks,
                            progressMap = uiState.progressMap,
                            onPlayItem = onPlayItem,
                            callbacksFor = mediaItemActions,
                            onOpenFilePicker = onOpenFilePicker
                        )
                    }
                    LibraryTab.PLAYLISTS -> {
                        PlaylistsTabContent(
                            favorites = uiState.favorites,
                            playlists = uiState.playlists,
                            selectedPlaylistId = uiState.selectedPlaylistId,
                            selectedPlaylistName = uiState.selectedPlaylistName,
                            selectedPlaylistItems = uiState.selectedPlaylistItems,
                            onOpenPlaylist = onOpenPlaylist,
                            onClosePlaylist = onClosePlaylist,
                            onCreatePlaylist = { name -> onCreatePlaylist(name, null) },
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

    if (showStreamSheet) {
        StreamUrlSheet(
            history = uiState.streamHistory,
            onDismiss = { showStreamSheet = false },
            onPlayUrl = onPlayNetworkStream,
            onDeleteHistoryItem = onDeleteStreamHistory,
            onClearHistory = onClearStreamHistory
        )
    }

    addToPlaylistTarget?.let { target ->
        AddToPlaylistSheet(
            item = target,
            playlists = uiState.playlists,
            onSelectPlaylist = { pid, pname -> onAddToPlaylist(pid, pname, target) },
            onCreatePlaylistWithItem = { pname -> onCreatePlaylist(pname, target) },
            onDismiss = { addToPlaylistTarget = null }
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
                    modifier = Modifier.testTag("start_over_button")
                ) {
                    Text(stringResource(R.string.start_over_button))
                }
            },
            confirmButton = {
                Button(
                    onClick = { onResolveResume(true) },
                    modifier = Modifier.testTag("resume_button")
                ) {
                    Text(stringResource(R.string.resume_button))
                }
            }
        )
    }
}

private data class MediaCardCallbacks(
    val isFavorite: Boolean,
    val onToggleFavorite: () -> Unit,
    val onAddToPlaylist: () -> Unit,
    val onMoveToVault: () -> Unit,
    val onTrimVideo: (() -> Unit)?,
    val onConvertToMp3: (() -> Unit)?,
    val onShare: () -> Unit,
    val onRename: () -> Unit,
    val onDelete: () -> Unit
)

@Composable
private fun LibraryTabBar(
    selectedTab: LibraryTab,
    videoCount: Int,
    folderCount: Int,
    audioCount: Int,
    playlistCount: Int,
    onSelectTab: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurfaceVariant,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val tabs = listOf(
                Triple(LibraryTab.VIDEOS, stringResource(R.string.tab_videos), videoCount),
                Triple(LibraryTab.FOLDERS, stringResource(R.string.tab_folders), folderCount),
                Triple(LibraryTab.AUDIO, stringResource(R.string.tab_audio), audioCount),
                Triple(LibraryTab.PLAYLISTS, stringResource(R.string.tab_playlists), playlistCount)
            )
            tabs.forEach { (tab, label, count) ->
                val selected = tab == selectedTab
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectTab(tab) }
                        .testTag("tab_${tab.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (count > 0) "$label ($count)" else label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) CyanElectric else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    permanentlyDenied: Boolean,
    onGrantClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurfaceVariant,
        border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = stringResource(R.string.permission_title), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(R.string.permission_rationale),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = if (permanentlyDenied) onSettingsClick else onGrantClick,
                    modifier = Modifier.testTag("grant_permission_button")
                ) {
                    if (permanentlyDenied) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.permission_settings))
                    } else {
                        Text(stringResource(R.string.permission_grant))
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoListGrid(
    items: List<MediaItem>,
    progressMap: Map<String, PlaybackProgressEntity>,
    onPlayItem: (List<MediaItem>, Int) -> Unit,
    callbacksFor: (MediaItem) -> MediaCardCallbacks,
    onOpenFilePicker: () -> Unit,
    emptyTitle: String,
    emptySubtitle: String
) {
    if (items.isEmpty()) {
        EmptyLibraryState(
            icon = Icons.Rounded.VideoLibrary,
            title = emptyTitle,
            subtitle = emptySubtitle,
            actionLabel = stringResource(R.string.action_open_file),
            onAction = onOpenFilePicker
        )
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 320.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(items, key = { _, item -> item.uriString }) { index, item ->
            VideoCard(
                item = item,
                progress = progressMap[item.mediaKey],
                callbacks = callbacksFor(item),
                onClick = { onPlayItem(items, index) }
            )
        }
    }
}

@Composable
private fun VideoCard(
    item: MediaItem,
    progress: PlaybackProgressEntity?,
    callbacks: MediaCardCallbacks,
    onClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("video_item_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(124.dp)
                    .height(74.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                MediaThumbnail(item = item, modifier = Modifier.fillMaxSize())

                if (item.durationMs > 0L) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.78f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(item.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (progress != null && progress.durationMs > 0L && progress.positionMs > 4000L) {
                    val fraction = (progress.positionMs.toFloat() / progress.durationMs.toFloat())
                        .coerceIn(0.02f, 1f)
                    LinearProgressIndicator(
                        progress = { fraction },
                        color = CyanElectric,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item.resolutionLabel?.let { res -> BadgeChip(text = res, highlight = true) }
                    if (item.extensionLabel.isNotEmpty()) BadgeChip(text = item.extensionLabel, highlight = false)
                    Text(
                        text = FormatUtils.formatFileSize(item.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = item.folderName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = callbacks.onToggleFavorite,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (callbacks.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (callbacks.isFavorite) "Remove Favourite" else "Add Favourite",
                        tint = if (callbacks.isFavorite) CyanElectric else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("video_more_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    MediaItemOverflowMenu(
                        expanded = menuExpanded,
                        callbacks = callbacks,
                        onDismiss = { menuExpanded = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaItemOverflowMenu(
    expanded: Boolean,
    callbacks: MediaCardCallbacks,
    onDismiss: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Add to Playlist") },
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
            onClick = { onDismiss(); callbacks.onAddToPlaylist() }
        )
        DropdownMenuItem(
            text = { Text(if (callbacks.isFavorite) "Remove from Favourites" else "Add to Favourites") },
            leadingIcon = {
                Icon(
                    if (callbacks.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null
                )
            },
            onClick = { onDismiss(); callbacks.onToggleFavorite() }
        )
        callbacks.onTrimVideo?.let { onTrim ->
            DropdownMenuItem(
                text = { Text("Trim Video") },
                leadingIcon = { Icon(Icons.Rounded.ContentCut, contentDescription = null) },
                onClick = { onDismiss(); onTrim() }
            )
        }
        callbacks.onConvertToMp3?.let { onMp3 ->
            DropdownMenuItem(
                text = { Text("Convert to MP3") },
                leadingIcon = { Icon(Icons.Rounded.AudioFile, contentDescription = null) },
                onClick = { onDismiss(); onMp3() }
            )
        }
        DropdownMenuItem(
            text = { Text("Move to Private Folder") },
            leadingIcon = { Icon(Icons.Rounded.Shield, contentDescription = null) },
            onClick = { onDismiss(); callbacks.onMoveToVault() }
        )
        DropdownMenuItem(
            text = { Text("Share") },
            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
            onClick = { onDismiss(); callbacks.onShare() }
        )
        DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
            onClick = { onDismiss(); callbacks.onRename() }
        )
        DropdownMenuItem(
            text = { Text("Delete") },
            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            onClick = { onDismiss(); callbacks.onDelete() }
        )
    }
}

@Composable
private fun FolderList(
    folders: List<MediaFolder>,
    onOpenFolder: (String) -> Unit,
    onOpenFilePicker: () -> Unit
) {
    if (folders.isEmpty()) {
        EmptyLibraryState(
            icon = Icons.Rounded.Folder,
            title = "No video folders",
            subtitle = "Grant media access or open a file using the system file picker.",
            actionLabel = stringResource(R.string.action_open_file),
            onAction = onOpenFilePicker
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(folders, key = { it.bucketId }) { folder ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenFolder(folder.bucketId) }
                    .testTag("folder_item_${folder.bucketId}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(50.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(28.dp))
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = folder.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${folder.itemCount} videos  •  ${FormatUtils.formatFileSize(folder.totalSizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioList(
    items: List<MediaItem>,
    progressMap: Map<String, PlaybackProgressEntity>,
    onPlayItem: (List<MediaItem>, Int) -> Unit,
    callbacksFor: (MediaItem) -> MediaCardCallbacks,
    onOpenFilePicker: () -> Unit
) {
    if (items.isEmpty()) {
        EmptyLibraryState(
            icon = Icons.Rounded.MusicNote,
            title = "No audio tracks",
            subtitle = "Grant audio access or open an audio file with \"Open file\".",
            actionLabel = stringResource(R.string.action_open_file),
            onAction = onOpenFilePicker
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(items, key = { _, item -> item.uriString }) { index, item ->
            val progress = progressMap[item.mediaKey]
            val callbacks = callbacksFor(item)
            var menuExpanded by remember { mutableStateOf(false) }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onPlayItem(items, index) }
                    .testTag("audio_item_${item.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        MediaThumbnail(item = item, modifier = Modifier.fillMaxSize())
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (item.extensionLabel.isNotEmpty()) BadgeChip(text = item.extensionLabel, highlight = false)
                            Text(
                                text = listOfNotNull(
                                    item.artist,
                                    FormatUtils.formatFileSize(item.sizeBytes)
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (progress != null && progress.durationMs > 0L && progress.positionMs > 4000L) {
                            LinearProgressIndicator(
                                progress = { (progress.positionMs.toFloat() / progress.durationMs.toFloat()).coerceIn(0.02f, 1f) },
                                color = CyanElectric,
                                trackColor = ObsidianSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().height(2.5.dp)
                            )
                        }
                    }

                    Text(
                        text = FormatUtils.formatDuration(item.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Audio options")
                        }
                        MediaItemOverflowMenu(
                            expanded = menuExpanded,
                            callbacks = callbacks,
                            onDismiss = { menuExpanded = false }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeChip(text: String, highlight: Boolean) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (highlight) CyanElectric.copy(alpha = 0.16f) else ObsidianSurfaceVariant
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (highlight) CyanElectric else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun EmptyLibraryState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
            Surface(shape = CircleShape, color = ObsidianSurfaceVariant, modifier = Modifier.size(72.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = icon, contentDescription = null, tint = VioletGlow, modifier = Modifier.size(34.dp))
                }
            }
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onAction) { Text(actionLabel) }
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
        color = ObsidianSurfaceVariant,
        tonalElevation = 6.dp,
        border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .clickable(onClick = onClick)
            .testTag("mini_player_bar")
    ) {
        Column {
            if (playbackState.durationMs > 0L) {
                LinearProgressIndicator(
                    progress = { (playbackState.currentPositionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f) },
                    color = CyanElectric,
                    trackColor = ObsidianSurface,
                    modifier = Modifier.fillMaxWidth().height(2.5.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))) {
                    MediaThumbnail(item = item, modifier = Modifier.fillMaxSize())
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${FormatUtils.formatDuration(playbackState.currentPositionMs)} • ${
                            if (playbackState.isPlaying) "Playing" else "Paused"
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanElectric
                    )
                }
                IconButton(onClick = onTogglePlayPause, modifier = Modifier.testTag("mini_player_play_pause")) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play"
                    )
                }
                IconButton(onClick = onStop, modifier = Modifier.testTag("mini_player_stop")) {
                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Stop playback")
                }
            }
        }
    }
}
