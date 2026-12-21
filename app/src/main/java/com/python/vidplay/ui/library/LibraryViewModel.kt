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
import com.python.vidplay.data.model.AspectRatioMode
import com.python.vidplay.data.model.LibraryTab
import com.python.vidplay.data.model.MediaFolder
import com.python.vidplay.data.model.MediaItem
import com.python.vidplay.data.model.OrientationMode
import com.python.vidplay.data.model.PopupSizePreset
import com.python.vidplay.data.model.RepeatMode
import com.python.vidplay.data.model.SlideshowTransition
import com.python.vidplay.data.model.SortField
import com.python.vidplay.data.model.SortOption
import com.python.vidplay.data.model.SubtitleBgPreset
import com.python.vidplay.data.model.SubtitleColorPreset
import com.python.vidplay.data.model.SubtitleSizePreset
import com.python.vidplay.data.model.ThemeMode
import com.python.vidplay.data.model.ThumbnailQuality
import com.python.vidplay.data.model.ViewMode
import com.python.vidplay.data.repository.DetailedMediaInfo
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
import kotlinx.coroutines.flow.first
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
    val repeat: RepeatMode? = null,
    val audioOnly: Boolean = false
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
    val viewingFavorites: Boolean = false,
    val searchQuery: String = "",
    val isSearchVisible: Boolean = false,
    val preferences: PlayerPreferences = PlayerPreferences(),
    val videos: List<MediaItem> = emptyList(),
    val allScannedFolders: List<MediaFolder> = emptyList(),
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
    val isVaultUnlocked: Boolean = false,
    val isScanning: Boolean = false,
    val hasStoragePermission: Boolean = false,
    val permissionPermanentlyDenied: Boolean = false,
    val pendingResumePrompt: PendingResumePrompt? = null,
    val pendingConsent: PendingMediaConsent? = null,
    val statusMessage: String? = null,
    val openPlayerEventId: Long = 0L,
    val thumbnailCacheBytes: Long = 0L,
    val totalVideoCount: Int = 0,
    val totalFolderCount: Int = 0,
    val totalAudioCount: Int = 0,
    val totalPlaylistCount: Int = 0
) {
    val sortOption: SortOption get() = preferences.sortOption
    val privatePinHash: String? get() = preferences.privatePinHash
    val nightModeEnabled: Boolean get() = preferences.nightModeEnabled
    val nightModeWarmth: Float get() = preferences.nightModeWarmth
}

@kotlin.OptIn(ExperimentalCoroutinesApi::class, UnstableApi::class)
class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VidPlayApplication
    private val mediaRepo = app.mediaLibraryRepository
    private val historyRepo = app.playbackHistoryRepository
    private val prefsRepo = app.preferencesRepository
    private val playlistRepo = app.playlistRepository
    private val fileOpsRepo = app.mediaFileOpsRepository
    private val vaultRepo = app.privateVaultRepository
    private val thumbnailManager = app.thumbnailManager

    @OptIn(UnstableApi::class)
    val videoTrimmer = VideoTrimmer(app)
    val audioConverter = AudioExtractorConverter(app)

    private val _rawVideos = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _rawAudio = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _selectedTab = MutableStateFlow(LibraryTab.VIDEOS)
    private val _selectedFolderBucketId = MutableStateFlow<String?>(null)
    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    private val _viewingFavorites = MutableStateFlow(false)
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
    private val _thumbnailCacheBytes = MutableStateFlow(0L)

    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val progressListFlow = historyRepo.allProgress
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val selectedPlaylistItemsFlow = _selectedPlaylistId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else playlistRepo.observePlaylistItems(id)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                thumbnailManager.updateQuality(prefs.thumbnailQuality)
            }
        }
        viewModelScope.launch {
            refreshThumbnailCacheSize()
        }
        viewModelScope.launch {
            videoTrimmer.state.collect { state ->
                if (state is TrimUiState.Completed) refreshLibrary()
            }
        }
        viewModelScope.launch {
            audioConverter.state.collect { state ->
                if (state is Mp3ExportUiState.Completed) refreshLibrary()
            }
        }
    }

    private data class CoreUiSlice(
        val rawVideos: List<MediaItem>,
        val rawAudio: List<MediaItem>,
        val tab: LibraryTab,
        val folderId: String?,
        val playlistId: Long?,
        val viewingFavorites: Boolean,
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
        val openEventId: Long,
        val cacheBytes: Long
    )

    private val coreSliceFlow = combine(
        _rawVideos,
        _rawAudio,
        _selectedTab,
        _selectedFolderBucketId,
        _selectedPlaylistId,
        _viewingFavorites,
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
            viewingFavorites = values[5] as Boolean,
            query = values[6] as String,
            searchVisible = values[7] as Boolean,
            prefs = values[8] as PlayerPreferences,
            progressList = values[9] as List<PlaybackProgressEntity>,
            streams = values[10] as List<StreamHistoryEntity>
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
        _openPlayerEventId,
        _thumbnailCacheBytes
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
            openEventId = values[12] as Long,
            cacheBytes = values[13] as Long
        )
    }

    val uiState: StateFlow<LibraryUiState> = combine(coreSliceFlow, extraSliceFlow) { core, extra ->
        val q = core.query.trim().lowercase()
        val prefs = core.prefs

        val visibilityFilteredVideos = core.rawVideos.filter { item ->
            val hiddenByName = !prefs.showHiddenFiles && (
                item.displayName.startsWith(".") ||
                    item.folderName.startsWith(".") ||
                    (item.filePath?.contains("/.") == true)
                )
            val hiddenByFolder = prefs.hiddenFolders.contains(item.bucketId)
            !hiddenByName && !hiddenByFolder
        }

        val allScannedFolders = mediaRepo.groupIntoFolders(
            core.rawVideos.filter { item ->
                prefs.showHiddenFiles || (!item.displayName.startsWith(".") && !item.folderName.startsWith("."))
            }
        )

        val sortedVideos = sortMedia(visibilityFilteredVideos, prefs.sortOption)
        val filteredVideos = if (q.isEmpty()) {
            sortedVideos
        } else {
            sortedVideos.filter {
                it.title.lowercase().contains(q) ||
                    it.displayName.lowercase().contains(q) ||
                    it.folderName.lowercase().contains(q)
            }
        }

        val visibleFolders = mediaRepo.groupIntoFolders(sortedVideos)
        val filteredFolders = if (q.isEmpty()) {
            visibleFolders
        } else {
            visibleFolders.filter { it.name.lowercase().contains(q) }
        }

        val folderVideos = if (core.folderId != null) {
            filteredVideos.filter { it.bucketId == core.folderId }
        } else {
            emptyList()
        }
        val folderName = core.folderId?.let { id ->
            visibleFolders.firstOrNull { it.bucketId == id }?.name
                ?: allScannedFolders.firstOrNull { it.bucketId == id }?.name
        }

        val visibilityFilteredAudio = core.rawAudio.filter { item ->
            prefs.showHiddenFiles || (!item.displayName.startsWith(".") && !item.folderName.startsWith("."))
        }
        val sortedAudio = sortMedia(visibilityFilteredAudio, prefs.sortOption)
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
            viewingFavorites = core.viewingFavorites,
            searchQuery = core.query,
            isSearchVisible = core.searchVisible,
            preferences = prefs,
            videos = filteredVideos,
            allScannedFolders = allScannedFolders,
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
            isVaultUnlocked = extra.isVaultUnlocked,
            isScanning = extra.scanning,
            hasStoragePermission = extra.hasPerm,
            permissionPermanentlyDenied = extra.permDenied,
            pendingResumePrompt = extra.pendingResume,
            pendingConsent = extra.pendingConsent,
            statusMessage = extra.statusMessage,
            openPlayerEventId = extra.openEventId,
            thumbnailCacheBytes = extra.cacheBytes,
            totalVideoCount = sortedVideos.size,
            totalFolderCount = visibleFolders.size,
            totalAudioCount = sortedAudio.size,
            totalPlaylistCount = extra.playlists.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LibraryUiState()
    )

    fun clearStatusMessage() { _statusMessage.value = null }
    fun showStatusMessage(msg: String) { _statusMessage.value = msg }

    fun updatePermissionState(granted: Boolean, permanentlyDenied: Boolean = false) {
        val wasGranted = _hasPermission.value
        _hasPermission.value = granted
        _permanentlyDenied.value = permanentlyDenied
        if (granted) {
            viewModelScope.launch {
                val rescan = prefsRepo.preferencesFlow.first().rescanOnStart
                if (!wasGranted || (_rawVideos.value.isEmpty() && _rawAudio.value.isEmpty()) || rescan) {
                    refreshLibrary()
                }
            }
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
            refreshThumbnailCacheSize()
        }
    }

    fun refreshThumbnailCacheSize() {
        viewModelScope.launch {
            _thumbnailCacheBytes.value = thumbnailManager.getCacheSizeBytes()
        }
    }

    fun clearThumbnailCache() {
        viewModelScope.launch {
            val freed = thumbnailManager.clearCache()
            _thumbnailCacheBytes.value = 0L
            _statusMessage.value = "Cleared ${FormatUtils.formatFileSize(freed)} thumbnail cache"
        }
    }

    suspend fun inspectMediaInfo(item: MediaItem): DetailedMediaInfo =
        thumbnailManager.inspectMediaInfo(item)

    fun selectTab(tab: LibraryTab) {
        _selectedTab.value = tab
        _viewingFavorites.value = false
        if (tab != LibraryTab.FOLDERS) _selectedFolderBucketId.value = null
        if (tab != LibraryTab.PLAYLISTS) _selectedPlaylistId.value = null
    }

    fun openFavoritesShortcut() {
        _selectedTab.value = LibraryTab.PLAYLISTS
        _selectedFolderBucketId.value = null
        _selectedPlaylistId.value = null
        _viewingFavorites.value = true
    }

    fun closeFavorites() { _viewingFavorites.value = false }
    fun openFolder(bucketId: String) { _selectedFolderBucketId.value = bucketId }
    fun closeFolder() { _selectedFolderBucketId.value = null }
    fun openPlaylist(playlistId: Long) { _selectedPlaylistId.value = playlistId; _viewingFavorites.value = false }
    fun closePlaylist() { _selectedPlaylistId.value = null }

    fun toggleSearch() {
        val next = !_isSearchVisible.value
        _isSearchVisible.value = next
        if (!next) _searchQuery.value = ""
    }

    fun setSearchQuery(query: String) { _searchQuery.value = query }

    fun toggleSortField(field: SortField) {
        val cur = uiState.value.sortOption
        val ascending = if (cur.field == field) !cur.ascending else (field == SortField.NAME)
        val target = SortOption.entries.firstOrNull { it.field == field && it.ascending == ascending }
            ?: SortOption.DATE_DESC
        setSortOption(target)
    }

    // Settings persistence actions
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    fun setUseAdaptiveColor(enabled: Boolean) = viewModelScope.launch { prefsRepo.setUseAdaptiveColor(enabled) }
    fun setViewMode(mode: ViewMode) = viewModelScope.launch { prefsRepo.setViewMode(mode) }
    fun setSortOption(option: SortOption) = viewModelScope.launch { prefsRepo.setSortOption(option) }
    fun setDefaultPlaybackSpeed(speed: Float) = viewModelScope.launch { prefsRepo.setDefaultPlaybackSpeed(speed) }
    fun setResumePlayback(enabled: Boolean) = viewModelScope.launch { prefsRepo.setResumePlayback(enabled) }
    fun setHardwareDecoding(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setHardwareDecoding(enabled)
        PlaybackService.activeService?.setHardwareDecoding(enabled)
    }
    fun setDefaultAspectRatio(mode: AspectRatioMode) = viewModelScope.launch { prefsRepo.setDefaultAspectRatio(mode) }
    fun setSwipeGesturesEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setSwipeGesturesEnabled(enabled) }
    fun setSwipeSensitivity(value: Float) = viewModelScope.launch { prefsRepo.setSwipeSensitivity(value) }
    fun setDoubleTapSkipSeconds(seconds: Int) = viewModelScope.launch { prefsRepo.setDoubleTapSkipSeconds(seconds) }
    fun setKeepScreenOn(enabled: Boolean) = viewModelScope.launch { prefsRepo.setKeepScreenOn(enabled) }
    fun setOrientationMode(mode: OrientationMode) = viewModelScope.launch { prefsRepo.setOrientationMode(mode) }
    fun setAutoPlayNext(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAutoPlayNext(enabled) }
    fun setAutoLoadSrt(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAutoLoadSrt(enabled) }
    fun setSubtitleSize(preset: SubtitleSizePreset) = viewModelScope.launch {
        prefsRepo.setSubtitleSize(preset)
        PlaybackService.activeService?.setSubtitleSizePreset(preset)
    }
    fun setSubtitleColor(color: SubtitleColorPreset) = viewModelScope.launch { prefsRepo.setSubtitleColor(color) }
    fun setSubtitleBackground(bg: SubtitleBgPreset) = viewModelScope.launch { prefsRepo.setSubtitleBackground(bg) }
    fun setDefaultSubtitleDelayMs(delayMs: Int) = viewModelScope.launch { prefsRepo.setDefaultSubtitleDelayMs(delayMs) }
    fun setDefaultAudioLanguage(lang: String) = viewModelScope.launch { prefsRepo.setDefaultAudioLanguage(lang) }
    fun setVolumeBoostLimitPercent(limit: Int) = viewModelScope.launch { prefsRepo.setVolumeBoostLimitPercent(limit) }
    fun setAudioOnlyDefault(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAudioOnlyDefault(enabled) }
    fun setBackgroundPlayEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setBackgroundPlayEnabled(enabled) }
    fun setVolumeBoostPercent(percent: Int) = viewModelScope.launch {
        prefsRepo.setVolumeBoostPercent(percent)
        PlaybackService.activeService?.setVolumeBoostPercent(percent)
    }
    fun setEqualizerConfig(enabled: Boolean, presetIndex: Int, preAmp: Float, bands: List<Float>) =
        viewModelScope.launch { prefsRepo.setEqualizerConfig(enabled, presetIndex, preAmp, bands) }
    fun setNightMode(enabled: Boolean, warmth: Float) = viewModelScope.launch { prefsRepo.setNightMode(enabled, warmth) }
    fun setPipEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setPipEnabled(enabled) }
    fun setPopupPlayerEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setPopupPlayerEnabled(enabled) }
    fun setPopupSize(size: PopupSizePreset) = viewModelScope.launch { prefsRepo.setPopupSize(size) }
    fun setSlideshowIntervalSeconds(seconds: Int) = viewModelScope.launch { prefsRepo.setSlideshowIntervalSeconds(seconds) }
    fun setSlideshowTransition(transition: SlideshowTransition) = viewModelScope.launch { prefsRepo.setSlideshowTransition(transition) }
    fun setSlideshowShuffle(enabled: Boolean) = viewModelScope.launch { prefsRepo.setSlideshowShuffle(enabled) }
    fun setSlideshowRepeat(enabled: Boolean) = viewModelScope.launch { prefsRepo.setSlideshowRepeat(enabled) }
    fun setSlideshowMusicEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setSlideshowMusicEnabled(enabled) }
    fun toggleFolderHidden(bucketId: String) = viewModelScope.launch {
        val current = uiState.value.preferences.hiddenFolders.toMutableSet()
        if (!current.add(bucketId)) current.remove(bucketId)
        prefsRepo.setHiddenFolders(current)
    }
    fun setShowHiddenFiles(enabled: Boolean) = viewModelScope.launch { prefsRepo.setShowHiddenFiles(enabled) }
    fun setRescanOnStart(enabled: Boolean) = viewModelScope.launch { prefsRepo.setRescanOnStart(enabled) }
    fun setThumbnailQuality(quality: ThumbnailQuality) = viewModelScope.launch { prefsRepo.setThumbnailQuality(quality) }
    fun setHidePrivateFromLibrary(enabled: Boolean) = viewModelScope.launch { prefsRepo.setHidePrivateFromLibrary(enabled) }
    fun setFlagSecurePrivate(enabled: Boolean) = viewModelScope.launch { prefsRepo.setFlagSecurePrivate(enabled) }
    fun setScreenshotFolder(folder: String) = viewModelScope.launch { prefsRepo.setScreenshotFolder(folder) }
    fun setTrimmedFolder(folder: String) = viewModelScope.launch { prefsRepo.setTrimmedFolder(folder) }
    fun setMp3Folder(folder: String) = viewModelScope.launch { prefsRepo.setMp3Folder(folder) }

    fun clearAllHistory() {
        viewModelScope.launch {
            historyRepo.clearAllProgress()
            historyRepo.clearStreamHistory()
            _statusMessage.value = "Watch history and network URLs cleared"
        }
    }

    fun removeVaultPin() {
        viewModelScope.launch {
            prefsRepo.setPrivatePinHash(null)
            _isVaultUnlocked.value = false
            _statusMessage.value = "Private Folder PIN removed"
        }
    }

    // Playback & Resume
    fun requestPlay(
        items: List<MediaItem>,
        index: Int,
        shuffle: Boolean? = null,
        repeat: RepeatMode? = null,
        audioOnly: Boolean = false
    ) {
        if (items.isEmpty() || index !in items.indices) return
        val item = items[index]
        viewModelScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            val saved = historyRepo.getProgress(item.mediaKey)
            val useAudioOnly = audioOnly || prefs.audioOnlyDefault
            if (prefs.resumePlayback &&
                saved != null &&
                saved.positionMs >= 5000L &&
                (saved.durationMs <= 0L || saved.positionMs < (saved.durationMs * 0.95).toLong())
            ) {
                _pendingResume.value = PendingResumePrompt(
                    items = items,
                    startIndex = index,
                    progress = saved,
                    shuffle = shuffle,
                    repeat = repeat,
                    audioOnly = useAudioOnly
                )
            } else {
                startPlayback(
                    items = items,
                    startIndex = index,
                    positionMs = 0L,
                    saved = if (prefs.resumePlayback) saved else null,
                    shuffle = shuffle,
                    repeat = repeat,
                    audioOnly = useAudioOnly,
                    prefs = prefs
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
        viewModelScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            startPlayback(
                items = items,
                startIndex = startIndex,
                positionMs = 0L,
                saved = null,
                shuffle = shuffle,
                repeat = repeat,
                audioOnly = prefs.audioOnlyDefault,
                prefs = prefs
            )
        }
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
        viewModelScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            if (resume) {
                startPlayback(
                    items = prompt.items,
                    startIndex = prompt.startIndex,
                    positionMs = prompt.progress.positionMs,
                    saved = prompt.progress,
                    shuffle = prompt.shuffle,
                    repeat = prompt.repeat,
                    audioOnly = prompt.audioOnly,
                    prefs = prefs
                )
            } else {
                historyRepo.clearProgress(prompt.items[prompt.startIndex].mediaKey)
                startPlayback(
                    items = prompt.items,
                    startIndex = prompt.startIndex,
                    positionMs = 0L,
                    saved = null,
                    shuffle = prompt.shuffle,
                    repeat = prompt.repeat,
                    audioOnly = prompt.audioOnly,
                    prefs = prefs
                )
            }
        }
    }

    fun dismissResumePrompt() { _pendingResume.value = null }

    fun openExternalUri(uri: Uri) {
        viewModelScope.launch {
            val item = mediaRepo.resolveExternalUri(uri)
            if (item.isNetworkStream) {
                historyRepo.recordStream(item.uriString, item.title)
                val prefs = prefsRepo.preferencesFlow.first()
                startPlayback(listOf(item), 0, 0L, null, prefs = prefs)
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
            val prefs = prefsRepo.preferencesFlow.first()
            startPlayback(listOf(item), 0, 0L, null, prefs = prefs)
        }
        return true
    }

    fun deleteStreamHistory(url: String) = viewModelScope.launch { historyRepo.deleteStream(url) }
    fun clearStreamHistory() = viewModelScope.launch { historyRepo.clearStreamHistory() }

    // Favorites & Playlists
    fun toggleFavorite(item: MediaItem) = viewModelScope.launch {
        val added = playlistRepo.toggleFavorite(item)
        _statusMessage.value = if (added) "Added \"${item.title}\" to Favourites" else "Removed \"${item.title}\" from Favourites"
    }

    fun createPlaylist(name: String, initialItems: List<MediaItem> = emptyList()) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val id = playlistRepo.createPlaylist(clean)
            initialItems.forEach { playlistRepo.addItemToPlaylist(id, it) }
            _statusMessage.value = if (initialItems.isNotEmpty()) {
                "Created \"$clean\" with ${initialItems.size} item(s)"
            } else {
                "Created playlist \"$clean\""
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) = viewModelScope.launch {
        playlistRepo.renamePlaylist(playlistId, newName)
    }

    fun deletePlaylist(playlistId: Long) = viewModelScope.launch {
        if (_selectedPlaylistId.value == playlistId) _selectedPlaylistId.value = null
        playlistRepo.deletePlaylist(playlistId)
        _statusMessage.value = "Playlist deleted"
    }

    fun addToPlaylist(playlistId: Long, playlistName: String, items: List<MediaItem>) = viewModelScope.launch {
        items.forEach { playlistRepo.addItemToPlaylist(playlistId, it) }
        _statusMessage.value = if (items.size == 1) {
            "Added \"${items.first().title}\" to $playlistName"
        } else {
            "Added ${items.size} items to $playlistName"
        }
    }

    fun removeFromPlaylist(itemId: Long, playlistId: Long) = viewModelScope.launch {
        playlistRepo.removeItemFromPlaylist(itemId, playlistId)
    }

    fun movePlaylistItem(items: List<PlaylistItemEntity>, fromIndex: Int, toIndex: Int, playlistId: Long) =
        viewModelScope.launch { playlistRepo.moveItem(items, fromIndex, toIndex, playlistId) }

    // Rename, Delete, Share
    fun buildShareIntent(item: MediaItem): Intent? = fileOpsRepo.buildShareIntent(item)

    fun buildBatchShareIntent(items: List<MediaItem>): Intent? {
        if (items.isEmpty()) return null
        if (items.size == 1) return buildShareIntent(items.first())
        val uris = ArrayList(items.map { it.uri })
        return Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = if (items.all { it.isAudio }) "audio/*" else "video/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.let { Intent.createChooser(it, "Share ${items.size} items") }
    }

    fun renameMedia(item: MediaItem, newBaseName: String) = viewModelScope.launch {
        when (val res = fileOpsRepo.renameMedia(item, newBaseName)) {
            is MediaOpResult.Success -> {
                refreshLibrary()
                _statusMessage.value = "Renamed successfully"
            }
            is MediaOpResult.NeedsConsent -> {
                _pendingConsent.value = PendingMediaConsent.RenameConsent(item, newBaseName, res.intentSender)
            }
            is MediaOpResult.Failed -> _statusMessage.value = res.message
        }
    }

    fun deleteMedia(item: MediaItem) = viewModelScope.launch {
        when (val res = fileOpsRepo.deleteMedia(item)) {
            is MediaOpResult.Success -> {
                refreshLibrary()
                _statusMessage.value = "Deleted \"${item.title}\""
            }
            is MediaOpResult.NeedsConsent -> {
                _pendingConsent.value = PendingMediaConsent.DeleteConsent(item, res.intentSender)
            }
            is MediaOpResult.Failed -> _statusMessage.value = res.message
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

    // Private Folder
    fun unlockVaultWithPin(pin: String): Boolean {
        val ok = PinCryptoHelper.verifyPin(pin, uiState.value.privatePinHash)
        if (ok) _isVaultUnlocked.value = true
        return ok
    }

    fun setupVaultPin(newPin: String) = viewModelScope.launch {
        prefsRepo.setPrivatePinHash(PinCryptoHelper.hashPin(newPin))
        _isVaultUnlocked.value = true
        _statusMessage.value = "Private Folder PIN saved"
    }

    fun lockVault() { _isVaultUnlocked.value = false }

    fun moveToPrivateVault(item: MediaItem) = viewModelScope.launch {
        _statusMessage.value = "Moving \"${item.title}\" to Private Folder…"
        when (val res = vaultRepo.moveToPrivateVault(item)) {
            is MoveToVaultResult.MovedAndDeletedOriginal -> {
                refreshLibrary()
                _statusMessage.value = "Moved \"${item.title}\" to Private Folder"
            }
            is MoveToVaultResult.CopiedNeedsConsentToDelete -> {
                _pendingConsent.value = PendingMediaConsent.MoveToVaultDeleteOriginalConsent(item, res.consentSender)
            }
            is MoveToVaultResult.CopiedOriginalKept -> {
                _statusMessage.value = "Copied to Private Folder (original kept: ${res.reason})"
            }
            is MoveToVaultResult.Failed -> _statusMessage.value = res.error
        }
    }

    fun restoreFromPrivateVault(entry: PrivateFileEntity) = viewModelScope.launch {
        _statusMessage.value = "Restoring \"${entry.title}\"…"
        when (val res = vaultRepo.restoreFromPrivateVault(entry)) {
            is RestoreFromVaultResult.Success -> {
                refreshLibrary()
                _statusMessage.value = "Restored \"${entry.title}\" to library"
            }
            is RestoreFromVaultResult.Failed -> _statusMessage.value = res.error
        }
    }

    fun deletePrivateEntry(entry: PrivateFileEntity) = viewModelScope.launch {
        vaultRepo.deletePrivateEntry(entry)
        _statusMessage.value = "Deleted \"${entry.title}\" from Private Folder"
    }

    fun renamePrivateEntry(entry: PrivateFileEntity, newBaseName: String) = viewModelScope.launch {
        val ext = entry.originalName.substringAfterLast('.', "")
        val clean = newBaseName.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
        if (clean.isEmpty()) return@launch
        val finalName = if (ext.isNotEmpty() && !clean.endsWith(".$ext", ignoreCase = true)) "$clean.$ext" else clean
        val ok = vaultRepo.renamePrivateEntry(entry, finalName)
        _statusMessage.value = if (ok) "Renamed in Private Folder" else "Failed to rename file"
    }

    private fun startPlayback(
        items: List<MediaItem>,
        startIndex: Int,
        positionMs: Long,
        saved: PlaybackProgressEntity?,
        shuffle: Boolean? = null,
        repeat: RepeatMode? = null,
        audioOnly: Boolean = false,
        prefs: PlayerPreferences
    ) {
        val delayUs = saved?.subtitleDelayUs ?: (prefs.defaultSubtitleDelayMs * 1000L)
        val speed = saved?.playbackSpeed ?: prefs.defaultPlaybackSpeed
        PlaybackService.startAndPlay(
            context = app,
            items = items,
            startIndex = startIndex,
            startPositionMs = positionMs,
            savedSubtitleUri = saved?.subtitleUri,
            savedSubtitleDelayUs = delayUs,
            savedSpeed = speed,
            shuffle = shuffle,
            repeat = repeat,
            audioOnly = audioOnly
        )
        if (!audioOnly) {
            _openPlayerEventId.update { it + 1L }
        }
    }

    private fun sortMedia(items: List<MediaItem>, sort: SortOption): List<MediaItem> {
        val base: Comparator<MediaItem> = when (sort.field) {
            SortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
            SortField.DATE_ADDED -> compareBy { it.dateAddedSec }
            SortField.DURATION -> compareBy { it.durationMs }
            SortField.SIZE -> compareBy { it.sizeBytes }
            SortField.RESOLUTION -> compareBy { it.resolutionPixels }
        }
        return items.sortedWith(if (sort.ascending) base else base.reversed())
    }

    @OptIn(UnstableApi::class)
    override fun onCleared() {
        super.onCleared()
        videoTrimmer.cancel()
        audioConverter.cancel()
    }
}
