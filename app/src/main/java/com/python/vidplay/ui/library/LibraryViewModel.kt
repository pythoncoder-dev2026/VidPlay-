package com.python.vidplay.ui.library

import android.app.Application
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.python.vidplay.VidPlayApplication
import com.python.vidplay.data.local.FavoriteEntity
import com.python.vidplay.data.local.PlaybackProgressEntity
import com.python.vidplay.data.local.PlayerPreferences
import com.python.vidplay.data.local.PlaylistItemEntity
import com.python.vidplay.data.local.PlaylistWithCount
import com.python.vidplay.data.local.PrivateFileEntity
import com.python.vidplay.data.local.StreamHistoryEntity
import com.python.vidplay.data.model.LibraryTab
import com.python.vidplay.data.model.MediaFolder
import com.python.vidplay.data.model.MediaItem
import com.python.vidplay.data.model.RepeatMode
import com.python.vidplay.data.model.SortOption
import com.python.vidplay.data.repository.MediaOpResult
import com.python.vidplay.data.repository.MoveToVaultResult
import com.python.vidplay.data.repository.RestoreFromVaultResult
import com.python.vidplay.media.AudioExtractorConverter
import com.python.vidplay.media.Mp3ExportUiState
import com.python.vidplay.media.TrimUiState
import com.python.vidplay.media.VideoTrimmer
import com.python.vidplay.player.PlaybackService
import com.python.vidplay.util.FormatUtils
import com.python.vidplay.util.PinCryptoHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PendingResumePrompt(
    val items: List<MediaItem>,
    val startIndex: Int,
    val progress: PlaybackProgressEntity,
    val shuffle: Boolean? = null,
    val repeat: RepeatMode? = null
)

sealed class PendingMediaConsent {
    abstract val intentSender: IntentSender

    data class DeleteConsent(
        val item: MediaItem,
        override val intentSender: IntentSender
    ) : PendingMediaConsent()

    data class RenameConsent(
        val item: MediaItem,
        val newBaseName: String,
        override val intentSender: IntentSender
    ) : PendingMediaConsent()

    data class MoveToVaultDeleteOriginalConsent(
        val item: MediaItem,
        override val intentSender: IntentSender
    ) : PendingMediaConsent()
}

data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.VIDEOS,
    val selectedFolderBucketId: String? = null,
    val selectedFolderName: String? = null,
    val selectedPlaylistId: Long? = null,
    val selectedPlaylistName: String? = null,
    val searchQuery: String = "",
    val isSearchVisible: Boolean = false,
    val sortOption: SortOption = SortOption.DATE_DESC,
    val videos: List<MediaItem> = emptyList(),
    val folders: List<MediaFolder> = emptyList(),
    val folderVideos: List<MediaItem> = emptyList(),
    val audioTracks: List<MediaItem> = emptyList(),
    val progressMap: Map<String, PlaybackProgressEntity> = emptyMap(),
    val streamHistory: List<StreamHistoryEntity> = emptyList(),
    val favorites: List<FavoriteEntity> = emptyList(),
    val favoriteKeys: Set<String> = emptySet(),
    val playlists: List<PlaylistWithCount> = emptyList(),
    val selectedPlaylistItems: List<PlaylistItemEntity> = emptyList(),
    val privateFiles: List<PrivateFileEntity> = emptyList(),
    val privatePinHash: String? = null,
    val isVaultUnlocked: Boolean = false,
    val nightModeEnabled: Boolean = false,
    val nightModeWarmth: Float = 0.45f,
    val isScanning: Boolean = false,
    val hasStoragePermission: Boolean = false,
    val permissionPermanentlyDenied: Boolean = false,
    val pendingResumePrompt: PendingResumePrompt? = null,
    val pendingConsent: PendingMediaConsent? = null,
    val statusMessage: String? = null,
    val openPlayerEventId: Long = 0L,
    val totalVideoCount: Int = 0,
    val totalFolderCount: Int = 0,
    val totalAudioCount: Int = 0,
    val totalPlaylistCount: Int = 0
)

@kotlin.OptIn(ExperimentalCoroutinesApi::class, UnstableApi::class)
class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VidPlayApplication
    private val mediaRepo = app.mediaLibraryRepository
    private val historyRepo = app.playbackHistoryRepository
    private val prefsRepo = app.preferencesRepository
    private val playlistRepo = app.playlistRepository
    private val fileOpsRepo = app.mediaFileOpsRepository
    private val vaultRepo = app.privateVaultRepository

    @OptIn(UnstableApi::class)
    val videoTrimmer = VideoTrimmer(app)
    val audioConverter = AudioExtractorConverter(app)

    private val _rawVideos = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _rawAudio = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _selectedTab = MutableStateFlow(LibraryTab.VIDEOS)
    private val _selectedFolderBucketId = MutableStateFlow<String?>(null)
    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _isSearchVisible = MutableStateFlow(false)
    private val _isScanning = MutableStateFlow(false)
    private val _hasPermission = MutableStateFlow(false)
    private val _permanentlyDenied = MutableStateFlow(false)
    private val _pendingResume = MutableStateFlow<PendingResumePrompt?>(null)
    private val _pendingConsent = MutableStateFlow<PendingMediaConsent?>(null)
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val _isVaultUnlocked = MutableStateFlow(false)
    private val _openPlayerEventId = MutableStateFlow(0L)

    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val progressListFlow = historyRepo.allProgress
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val selectedPlaylistItemsFlow = _selectedPlaylistId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else playlistRepo.observePlaylistItems(id)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        // Refresh library automatically when trim or MP3 export finishes
        viewModelScope.launch {
            videoTrimmer.state.collect { state ->
                if (state is TrimUiState.Completed) {
                    refreshLibrary()
                }
            }
        }
        viewModelScope.launch {
            audioConverter.state.collect { state ->
                if (state is Mp3ExportUiState.Completed) {
                    refreshLibrary()
                }
            }
        }
    }

    private data class CoreUiSlice(
        val rawVideos: List<MediaItem>,
        val rawAudio: List<MediaItem>,
        val tab: LibraryTab,
        val folderId: String?,
        val playlistId: Long?,
        val query: String,
        val searchVisible: Boolean,
        val prefs: PlayerPreferences,
        val progressList: List<PlaybackProgressEntity>,
        val streams: List<StreamHistoryEntity>
    )

    private data class ExtraUiSlice(
        val favorites: List<FavoriteEntity>,
        val favoriteKeys: List<String>,
        val playlists: List<PlaylistWithCount>,
        val selectedPlaylistItems: List<PlaylistItemEntity>,
        val privateFiles: List<PrivateFileEntity>,
        val isVaultUnlocked: Boolean,
        val scanning: Boolean,
        val hasPerm: Boolean,
        val permDenied: Boolean,
        val pendingResume: PendingResumePrompt?,
        val pendingConsent: PendingMediaConsent?,
        val statusMessage: String?,
        val openEventId: Long
    )

    private val coreSliceFlow = combine(
        _rawVideos,
        _rawAudio,
        _selectedTab,
        _selectedFolderBucketId,
        _selectedPlaylistId,
        _searchQuery,
        _isSearchVisible,
        prefsRepo.preferencesFlow,
        progressListFlow,
        historyRepo.streamHistory
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        CoreUiSlice(
            rawVideos = values[0] as List<MediaItem>,
            rawAudio = values[1] as List<MediaItem>,
            tab = values[2] as LibraryTab,
            folderId = values[3] as String?,
            playlistId = values[4] as Long?,
            query = values[5] as String,
            searchVisible = values[6] as Boolean,
            prefs = values[7] as PlayerPreferences,
            progressList = values[8] as List<PlaybackProgressEntity>,
            streams = values[9] as List<StreamHistoryEntity>
        )
    }

    private val extraSliceFlow = combine(
        playlistRepo.favorites,
        playlistRepo.favoriteKeys,
        playlistRepo.playlists,
        selectedPlaylistItemsFlow,
        vaultRepo.privateFiles,
        _isVaultUnlocked,
        _isScanning,
        _hasPermission,
        _permanentlyDenied,
        _pendingResume,
        _pendingConsent,
        _statusMessage,
        _openPlayerEventId
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        ExtraUiSlice(
            favorites = values[0] as List<FavoriteEntity>,
            favoriteKeys = values[1] as List<String>,
            playlists = values[2] as List<PlaylistWithCount>,
            selectedPlaylistItems = values[3] as List<PlaylistItemEntity>,
            privateFiles = values[4] as List<PrivateFileEntity>,
            isVaultUnlocked = values[5] as Boolean,
            scanning = values[6] as Boolean,
            hasPerm = values[7] as Boolean,
            permDenied = values[8] as Boolean,
            pendingResume = values[9] as PendingResumePrompt?,
            pendingConsent = values[10] as PendingMediaConsent?,
            statusMessage = values[11] as String?,
            openEventId = values[12] as Long
        )
    }

    val uiState: StateFlow<LibraryUiState> = combine(coreSliceFlow, extraSliceFlow) { core, extra ->
        val q = core.query.trim().lowercase()
        val sortedVideos = sortMedia(core.rawVideos, core.prefs.sortOption)
        val filteredVideos = if (q.isEmpty()) {
            sortedVideos
        } else {
            sortedVideos.filter {
                it.title.lowercase().contains(q) ||
                    it.displayName.lowercase().contains(q) ||
                    it.folderName.lowercase().contains(q)
            }
        }

        val allFolders = mediaRepo.groupIntoFolders(sortedVideos)
        val filteredFolders = if (q.isEmpty()) {
            allFolders
        } else {
            allFolders.filter { it.name.lowercase().contains(q) }
        }

        val folderVideos = if (core.folderId != null) {
            filteredVideos.filter { it.bucketId == core.folderId }
        } else {
            emptyList()
        }
        val folderName = core.folderId?.let { id ->
            allFolders.firstOrNull { it.bucketId == id }?.name
        }

        val sortedAudio = sortMedia(core.rawAudio, core.prefs.sortOption)
        val filteredAudio = if (q.isEmpty()) {
            sortedAudio
        } else {
            sortedAudio.filter {
                it.title.lowercase().contains(q) ||
                    it.displayName.lowercase().contains(q) ||
                    (it.artist?.lowercase()?.contains(q) == true)
            }
        }

        val playlistName = core.playlistId?.let { pid ->
            extra.playlists.firstOrNull { it.id == pid }?.name
        }

        LibraryUiState(
            selectedTab = core.tab,
            selectedFolderBucketId = core.folderId,
            selectedFolderName = folderName,
            selectedPlaylistId = core.playlistId,
            selectedPlaylistName = playlistName,
            searchQuery = core.query,
            isSearchVisible = core.searchVisible,
            sortOption = core.prefs.sortOption,
            videos = filteredVideos,
            folders = filteredFolders,
            folderVideos = folderVideos,
            audioTracks = filteredAudio,
            progressMap = core.progressList.associateBy { it.mediaKey },
            streamHistory = core.streams,
            favorites = extra.favorites,
            favoriteKeys = extra.favoriteKeys.toSet(),
            playlists = extra.playlists,
            selectedPlaylistItems = extra.selectedPlaylistItems,
            privateFiles = extra.privateFiles,
            privatePinHash = core.prefs.privatePinHash,
            isVaultUnlocked = extra.isVaultUnlocked,
            nightModeEnabled = core.prefs.nightModeEnabled,
            nightModeWarmth = core.prefs.nightModeWarmth,
            isScanning = extra.scanning,
            hasStoragePermission = extra.hasPerm,
            permissionPermanentlyDenied = extra.permDenied,
            pendingResumePrompt = extra.pendingResume,
            pendingConsent = extra.pendingConsent,
            statusMessage = extra.statusMessage,
            openPlayerEventId = extra.openEventId,
            totalVideoCount = core.rawVideos.size,
            totalFolderCount = allFolders.size,
            totalAudioCount = core.rawAudio.size,
            totalPlaylistCount = extra.playlists.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LibraryUiState()
    )

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showStatusMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun updatePermissionState(granted: Boolean, permanentlyDenied: Boolean = false) {
        val wasGranted = _hasPermission.value
        _hasPermission.value = granted
        _permanentlyDenied.value = permanentlyDenied
        if (granted && (!wasGranted || (_rawVideos.value.isEmpty() && _rawAudio.value.isEmpty()))) {
            refreshLibrary()
        }
    }

    fun refreshLibrary() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val videos = mediaRepo.scanVideos()
            val audio = mediaRepo.scanAudio()
            _rawVideos.value = videos
            _rawAudio.value = audio
            _isScanning.value = false
        }
    }

    fun selectTab(tab: LibraryTab) {
        _selectedTab.value = tab
        if (tab != LibraryTab.FOLDERS) {
            _selectedFolderBucketId.value = null
        }
        if (tab != LibraryTab.PLAYLISTS) {
            _selectedPlaylistId.value = null
        }
    }

    fun openFolder(bucketId: String) {
        _selectedFolderBucketId.value = bucketId
    }

    fun closeFolder() {
        _selectedFolderBucketId.value = null
    }

    fun openPlaylist(playlistId: Long) {
        _selectedPlaylistId.value = playlistId
    }

    fun closePlaylist() {
        _selectedPlaylistId.value = null
    }

    fun toggleSearch() {
        val next = !_isSearchVisible.value
        _isSearchVisible.value = next
        if (!next) {
            _searchQuery.value = ""
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(option: SortOption) {
        viewModelScope.launch {
            prefsRepo.setSortOption(option)
        }
    }

    fun setNightMode(enabled: Boolean, warmth: Float) {
        viewModelScope.launch {
            prefsRepo.setNightMode(enabled, warmth)
        }
    }

    // Playback & Resume
    fun requestPlay(
        items: List<MediaItem>,
        index: Int,
        shuffle: Boolean? = null,
        repeat: RepeatMode? = null
    ) {
        if (items.isEmpty() || index !in items.indices) return
        val item = items[index]
        viewModelScope.launch {
            val saved = historyRepo.getProgress(item.mediaKey)
            if (saved != null &&
                saved.positionMs >= 5000L &&
                (saved.durationMs <= 0L || saved.positionMs < (saved.durationMs * 0.95).toLong())
            ) {
                _pendingResume.value = PendingResumePrompt(
                    items = items,
                    startIndex = index,
                    progress = saved,
                    shuffle = shuffle,
                    repeat = repeat
                )
            } else {
                startPlayback(
                    items = items,
                    startIndex = index,
                    positionMs = 0L,
                    saved = saved,
                    shuffle = shuffle,
                    repeat = repeat
                )
            }
        }
    }

    fun playItemsImmediately(
        items: List<MediaItem>,
        startIndex: Int,
        shuffle: Boolean? = null,
        repeat: RepeatMode? = null
    ) {
        if (items.isEmpty() || startIndex !in items.indices) return
        startPlayback(
            items = items,
            startIndex = startIndex,
            positionMs = 0L,
            saved = null,
            shuffle = shuffle,
            repeat = repeat
        )
    }

    fun playOutputUri(uriString: String, isAudio: Boolean, title: String) {
        val uri = Uri.parse(uriString)
        val item = MediaItem(
            id = uriString.hashCode().toLong(),
            uriString = uriString,
            filePath = uri.path,
            displayName = title,
            title = title.substringBeforeLast('.').ifBlank { title },
            durationMs = 0L,
            sizeBytes = 0L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            mimeType = if (isAudio) "audio/mpeg" else "video/mp4",
            folderName = "vidPlay",
            bucketId = "vidplay_output",
            isAudio = isAudio
        )
        playItemsImmediately(listOf(item), 0)
    }

    fun resolveResumeChoice(resume: Boolean) {
        val prompt = _pendingResume.value ?: return
        _pendingResume.value = null
        if (resume) {
            startPlayback(
                items = prompt.items,
                startIndex = prompt.startIndex,
                positionMs = prompt.progress.positionMs,
                saved = prompt.progress,
                shuffle = prompt.shuffle,
                repeat = prompt.repeat
            )
        } else {
            viewModelScope.launch {
                historyRepo.clearProgress(prompt.items[prompt.startIndex].mediaKey)
            }
            startPlayback(
                items = prompt.items,
                startIndex = prompt.startIndex,
                positionMs = 0L,
                saved = null,
                shuffle = prompt.shuffle,
                repeat = prompt.repeat
            )
        }
    }

    fun dismissResumePrompt() {
        _pendingResume.value = null
    }

    fun openExternalUri(uri: Uri) {
        viewModelScope.launch {
            val item = mediaRepo.resolveExternalUri(uri)
            if (item.isNetworkStream) {
                historyRepo.recordStream(item.uriString, item.title)
                startPlayback(listOf(item), 0, 0L, null)
            } else {
                requestPlay(listOf(item), 0)
            }
        }
    }

    fun playNetworkStream(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (!FormatUtils.isValidStreamUrl(trimmed)) return false
        viewModelScope.launch {
            val uri = Uri.parse(trimmed)
            val title = uri.lastPathSegment?.takeIf { it.isNotBlank() } ?: uri.host ?: "Stream"
            historyRepo.recordStream(trimmed, title)
            val item = MediaItem(
                id = trimmed.hashCode().toLong(),
                uriString = trimmed,
                filePath = null,
                displayName = title,
                title = title,
                durationMs = 0L,
                sizeBytes = 0L,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                mimeType = "video/*",
                folderName = uri.host ?: "Network Stream",
                bucketId = "network",
                isAudio = false,
                isNetworkStream = true
            )
            startPlayback(listOf(item), 0, 0L, null)
        }
        return true
    }

    fun deleteStreamHistory(url: String) {
        viewModelScope.launch {
            historyRepo.deleteStream(url)
        }
    }

    fun clearStreamHistory() {
        viewModelScope.launch {
            historyRepo.clearStreamHistory()
        }
    }

    // Favorites & Playlists
    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            val added = playlistRepo.toggleFavorite(item)
            _statusMessage.value = if (added) {
                "Added \"${item.title}\" to Favourites"
            } else {
                "Removed \"${item.title}\" from Favourites"
            }
        }
    }

    fun createPlaylist(name: String, initialItem: MediaItem? = null) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val id = playlistRepo.createPlaylist(clean)
            if (initialItem != null) {
                playlistRepo.addItemToPlaylist(id, initialItem)
                _statusMessage.value = "Created \"$clean\" and added track"
            } else {
                _statusMessage.value = "Created playlist \"$clean\""
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            playlistRepo.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            if (_selectedPlaylistId.value == playlistId) {
                _selectedPlaylistId.value = null
            }
            playlistRepo.deletePlaylist(playlistId)
            _statusMessage.value = "Playlist deleted"
        }
    }

    fun addToPlaylist(playlistId: Long, playlistName: String, item: MediaItem) {
        viewModelScope.launch {
            playlistRepo.addItemToPlaylist(playlistId, item)
            _statusMessage.value = "Added \"${item.title}\" to $playlistName"
        }
    }

    fun removeFromPlaylist(itemId: Long, playlistId: Long) {
        viewModelScope.launch {
            playlistRepo.removeItemFromPlaylist(itemId, playlistId)
        }
    }

    fun movePlaylistItem(items: List<PlaylistItemEntity>, fromIndex: Int, toIndex: Int, playlistId: Long) {
        viewModelScope.launch {
            playlistRepo.moveItem(items, fromIndex, toIndex, playlistId)
        }
    }

    // Rename, Delete, Share (MediaStore consent aware)
    fun buildShareIntent(item: MediaItem): Intent? = fileOpsRepo.buildShareIntent(item)

    fun renameMedia(item: MediaItem, newBaseName: String) {
        viewModelScope.launch {
            when (val res = fileOpsRepo.renameMedia(item, newBaseName)) {
                is MediaOpResult.Success -> {
                    refreshLibrary()
                    _statusMessage.value = "Renamed successfully"
                }
                is MediaOpResult.NeedsConsent -> {
                    _pendingConsent.value = PendingMediaConsent.RenameConsent(
                        item = item,
                        newBaseName = newBaseName,
                        intentSender = res.intentSender
                    )
                }
                is MediaOpResult.Failed -> {
                    _statusMessage.value = res.message
                }
            }
        }
    }

    fun deleteMedia(item: MediaItem) {
        viewModelScope.launch {
            when (val res = fileOpsRepo.deleteMedia(item)) {
                is MediaOpResult.Success -> {
                    refreshLibrary()
                    _statusMessage.value = "Deleted \"${item.title}\""
                }
                is MediaOpResult.NeedsConsent -> {
                    _pendingConsent.value = PendingMediaConsent.DeleteConsent(
                        item = item,
                        intentSender = res.intentSender
                    )
                }
                is MediaOpResult.Failed -> {
                    _statusMessage.value = res.message
                }
            }
        }
    }

    fun onConsentLauncherResult(granted: Boolean) {
        val consent = _pendingConsent.value ?: return
        _pendingConsent.value = null
        viewModelScope.launch {
            if (!granted) {
                _statusMessage.value = when (consent) {
                    is PendingMediaConsent.MoveToVaultDeleteOriginalConsent ->
                        "Copied to Private Folder (original kept because delete was cancelled)"
                    else -> "Permission cancelled"
                }
                return@launch
            }
            when (consent) {
                is PendingMediaConsent.DeleteConsent -> {
                    when (val res = fileOpsRepo.completeDeleteAfterConsent(consent.item)) {
                        is MediaOpResult.Success -> {
                            refreshLibrary()
                            _statusMessage.value = "Deleted \"${consent.item.title}\""
                        }
                        is MediaOpResult.Failed -> _statusMessage.value = res.message
                        is MediaOpResult.NeedsConsent -> Unit
                    }
                }
                is PendingMediaConsent.RenameConsent -> {
                    when (val res = fileOpsRepo.completeRenameAfterConsent(consent.item, consent.newBaseName)) {
                        is MediaOpResult.Success -> {
                            refreshLibrary()
                            _statusMessage.value = "Renamed successfully"
                        }
                        is MediaOpResult.Failed -> _statusMessage.value = res.message
                        is MediaOpResult.NeedsConsent -> Unit
                    }
                }
                is PendingMediaConsent.MoveToVaultDeleteOriginalConsent -> {
                    when (val res = fileOpsRepo.completeDeleteAfterConsent(consent.item)) {
                        is MediaOpResult.Success -> {
                            refreshLibrary()
                            _statusMessage.value = "Moved \"${consent.item.title}\" to Private Folder"
                        }
                        is MediaOpResult.Failed -> {
                            _statusMessage.value = "Copied to Private Folder, original delete failed: ${res.message}"
                        }
                        is MediaOpResult.NeedsConsent -> Unit
                    }
                }
            }
        }
    }

    // Private Folder (PIN + Verified Move In / Out)
    fun unlockVaultWithPin(pin: String): Boolean {
        val ok = PinCryptoHelper.verifyPin(pin, uiState.value.privatePinHash)
        if (ok) {
            _isVaultUnlocked.value = true
        }
        return ok
    }

    fun setupVaultPin(newPin: String) {
        viewModelScope.launch {
            val hash = PinCryptoHelper.hashPin(newPin)
            prefsRepo.setPrivatePinHash(hash)
            _isVaultUnlocked.value = true
            _statusMessage.value = "Private Folder PIN saved"
        }
    }

    fun lockVault() {
        _isVaultUnlocked.value = false
    }

    fun moveToPrivateVault(item: MediaItem) {
        viewModelScope.launch {
            _statusMessage.value = "Moving \"${item.title}\" to Private Folder…"
            when (val res = vaultRepo.moveToPrivateVault(item)) {
                is MoveToVaultResult.MovedAndDeletedOriginal -> {
                    refreshLibrary()
                    _statusMessage.value = "Moved \"${item.title}\" to Private Folder"
                }
                is MoveToVaultResult.CopiedNeedsConsentToDelete -> {
                    _pendingConsent.value = PendingMediaConsent.MoveToVaultDeleteOriginalConsent(
                        item = item,
                        intentSender = res.consentSender
                    )
                }
                is MoveToVaultResult.CopiedOriginalKept -> {
                    _statusMessage.value = "Copied to Private Folder (original kept: ${res.reason})"
                }
                is MoveToVaultResult.Failed -> {
                    _statusMessage.value = res.error
                }
            }
        }
    }

    fun restoreFromPrivateVault(entry: PrivateFileEntity) {
        viewModelScope.launch {
            _statusMessage.value = "Restoring \"${entry.title}\"…"
            when (val res = vaultRepo.restoreFromPrivateVault(entry)) {
                is RestoreFromVaultResult.Success -> {
                    refreshLibrary()
                    _statusMessage.value = "Restored \"${entry.title}\" to library"
                }
                is RestoreFromVaultResult.Failed -> {
                    _statusMessage.value = res.error
                }
            }
        }
    }

    fun deletePrivateEntry(entry: PrivateFileEntity) {
        viewModelScope.launch {
            vaultRepo.deletePrivateEntry(entry)
            _statusMessage.value = "Deleted \"${entry.title}\" from Private Folder"
        }
    }

    fun renamePrivateEntry(entry: PrivateFileEntity, newBaseName: String) {
        viewModelScope.launch {
            val ext = entry.originalName.substringAfterLast('.', "")
            val clean = newBaseName.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
            if (clean.isEmpty()) return@launch
            val finalName = if (ext.isNotEmpty() && !clean.endsWith(".$ext", ignoreCase = true)) {
                "$clean.$ext"
            } else {
                clean
            }
            val ok = vaultRepo.renamePrivateEntry(entry, finalName)
            _statusMessage.value = if (ok) "Renamed in Private Folder" else "Failed to rename file"
        }
    }

    private fun startPlayback(
        items: List<MediaItem>,
        startIndex: Int,
        positionMs: Long,
        saved: PlaybackProgressEntity?,
        shuffle: Boolean? = null,
        repeat: RepeatMode? = null
    ) {
        PlaybackService.startAndPlay(
            context = app,
            items = items,
            startIndex = startIndex,
            startPositionMs = positionMs,
            savedSubtitleUri = saved?.subtitleUri,
            savedSubtitleDelayUs = saved?.subtitleDelayUs ?: 0L,
            savedSpeed = saved?.playbackSpeed ?: 1.0f,
            shuffle = shuffle,
            repeat = repeat
        )
        _openPlayerEventId.update { it + 1L }
    }

    private fun sortMedia(items: List<MediaItem>, sort: SortOption): List<MediaItem> {
        return when (sort) {
            SortOption.DATE_DESC -> items.sortedByDescending { it.dateAddedSec }
            SortOption.DATE_ASC -> items.sortedBy { it.dateAddedSec }
            SortOption.NAME_ASC -> items.sortedBy { it.title.lowercase() }
            SortOption.NAME_DESC -> items.sortedByDescending { it.title.lowercase() }
            SortOption.SIZE_DESC -> items.sortedByDescending { it.sizeBytes }
            SortOption.DURATION_DESC -> items.sortedByDescending { it.durationMs }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCleared() {
        super.onCleared()
        videoTrimmer.cancel()
        audioConverter.cancel()
    }
}
