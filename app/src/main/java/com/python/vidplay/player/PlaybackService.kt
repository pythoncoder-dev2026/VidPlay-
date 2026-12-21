package com.python.vidplay.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.provider.MediaStore
import android.provider.Settings
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.system.Os
import android.system.OsConstants
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media.session.MediaButtonReceiver
import com.python.vidplay.MainActivity
import com.python.vidplay.R
import com.python.vidplay.VidPlayApplication
import com.python.vidplay.data.local.PlaybackProgressEntity
import com.python.vidplay.data.model.AspectRatioMode
import com.python.vidplay.data.model.MediaItem
import com.python.vidplay.data.model.RepeatMode
import com.python.vidplay.data.model.SleepTimerMode
import com.python.vidplay.data.model.SubtitleBgPreset
import com.python.vidplay.data.model.SubtitleColorPreset
import com.python.vidplay.data.model.SubtitleSizePreset
import com.python.vidplay.data.model.TrackOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class PlaybackService : Service(), AudioManager.OnAudioFocusChangeListener {

    inner class LocalBinder : Binder() {
        fun getService(): PlaybackService = this@PlaybackService
    }

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var libVLC: LibVLC
    private lateinit var mediaPlayer: MediaPlayer
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private lateinit var notificationManager: NotificationManager
    private lateinit var popupController: PopupOverlayController

    private var wakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var pausedByFocusLoss = false

    private var attachedLayout: VLCVideoLayout? = null
    private var activePfd: ParcelFileDescriptor? = null
    private var pendingSeekMs: Long = 0L
    private var pendingSubtitleUri: String? = null
    private var pendingSubtitleDelayUs: Long = 0L
    private var retriedWithSoftware = false
    private var hasStartedPlaybackForCurrent = false
    private var currentArtBitmap: Bitmap? = null
    private var fallbackLogoBitmap: Bitmap? = null

    private var savedVideoTrackId: Int = -1
    private var activeEqualizer: MediaPlayer.Equalizer? = null

    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastProgressSaveMs: Long = 0L

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                if (_uiState.value.isPlaying) {
                    pause()
                }
            }
        }
    }

    private var noisyReceiverRegistered = false

    override fun onCreate() {
        super.onCreate()
        activeService = this
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "vidPlay::AudioWakeLock").apply {
            setReferenceCounted(false)
        }

        popupController = PopupOverlayController(
            context = this,
            onAttachVlcLayout = { layout -> attachVideoView(layout) },
            onDetachVlcLayout = { layout -> detachVideoView(layout) },
            onPlayPause = { togglePlayPause() },
            onNext = { playNext() },
            onSeekTo = { pos -> seekTo(pos) },
            onExpand = { exitPopupPlayer(openFullscreen = true) },
            onClose = {
                exitPopupPlayer(openFullscreen = false)
                pause()
            }
        )

        createNotificationChannel()
        initMediaSession()
        initVlc(_uiState.value.subtitleSizePreset)
        loadInitialEqualizerMetadata()

        serviceScope.launch {
            val prefsRepo = (application as VidPlayApplication).preferencesRepository
            val prefs = prefsRepo.preferencesFlow.first()
            val bandCount = runCatching { MediaPlayer.Equalizer.getBandCount() }.getOrDefault(10)
            val bands = if (prefs.eqBands.size == bandCount) {
                prefs.eqBands
            } else {
                List(bandCount) { 0f }
            }
            val clampedVol = prefs.volumeBoostPercent.coerceIn(0, prefs.volumeBoostLimitPercent)
            _uiState.update { state ->
                state.copy(
                    hardwareDecodingEnabled = prefs.hardwareDecoding,
                    aspectRatioMode = prefs.defaultAspectRatio,
                    subtitleSizePreset = prefs.subtitleSize,
                    subtitleColorPreset = prefs.subtitleColor,
                    subtitleBgPreset = prefs.subtitleBackground,
                    autoLoadSrt = prefs.autoLoadSrt,
                    defaultAudioLanguage = prefs.defaultAudioLanguage,
                    volumeBoostPercent = clampedVol,
                    volumeBoostLimitPercent = prefs.volumeBoostLimitPercent,
                    backgroundPlayEnabled = prefs.backgroundPlayEnabled,
                    popupSizePreset = prefs.popupSize,
                    screenshotFolder = prefs.screenshotFolder,
                    equalizer = state.equalizer.copy(
                        enabled = prefs.eqEnabled,
                        presetIndex = prefs.eqPresetIndex,
                        preAmpDb = prefs.eqPreAmp,
                        bandLevelsDb = bands
                    )
                )
            }
            applyEqualizerFromState()
            applyAspectRatio(prefs.defaultAspectRatio)
            mediaPlayer.volume = clampedVol

            prefsRepo.preferencesFlow.collect { updated ->
                val newVol = _uiState.value.volumeBoostPercent.coerceIn(0, updated.volumeBoostLimitPercent)
                _uiState.update { state ->
                    state.copy(
                        hardwareDecodingEnabled = updated.hardwareDecoding,
                        subtitleSizePreset = updated.subtitleSize,
                        subtitleColorPreset = updated.subtitleColor,
                        subtitleBgPreset = updated.subtitleBackground,
                        autoLoadSrt = updated.autoLoadSrt,
                        defaultAudioLanguage = updated.defaultAudioLanguage,
                        volumeBoostLimitPercent = updated.volumeBoostLimitPercent,
                        volumeBoostPercent = newVol,
                        backgroundPlayEnabled = updated.backgroundPlayEnabled,
                        popupSizePreset = updated.popupSize,
                        screenshotFolder = updated.screenshotFolder
                    )
                }
            }
        }

        serviceScope.launch(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            fallbackLogoBitmap = BitmapFactory.decodeResource(resources, R.drawable.logo, opts)
        }
        consumePendingPlayIfAny(this)
    }

    private fun initVlc(
        subSize: SubtitleSizePreset,
        subColor: SubtitleColorPreset = _uiState.value.subtitleColorPreset,
        subBg: SubtitleBgPreset = _uiState.value.subtitleBgPreset,
        audioLang: String = _uiState.value.defaultAudioLanguage
    ) {
        LibVLC.loadLibraries()
        restoreStandardFileDescriptors()
        val options = arrayListOf(
            "--no-drop-late-frames",
            "--no-skip-frames",
            "--rtsp-tcp",
            "--network-caching=1500",
            "--file-caching=500",
            "--live-caching=1500",
            "--audio-time-stretch",
            "--freetype-rel-fontsize=${subSize.relFontSize}",
            "--freetype-color=${subColor.vlcColorInt}",
            "--freetype-background-opacity=${subBg.vlcOpacity}"
        )
        if (audioLang.isNotBlank()) {
            options.add("--audio-language=${audioLang.trim()}")
        }
        libVLC = LibVLC(this, options)
        restoreStandardFileDescriptors()
        mediaPlayer = MediaPlayer(libVLC).apply {
            setEventListener(::handleVlcEvent)
        }
    }

    private fun loadInitialEqualizerMetadata() {
        runCatching {
            val presetCount = MediaPlayer.Equalizer.getPresetCount()
            val presets = List(presetCount) { idx ->
                MediaPlayer.Equalizer.getPresetName(idx) ?: "Preset ${idx + 1}"
            }
            val bandCount = MediaPlayer.Equalizer.getBandCount()
            val freqs = List(bandCount) { idx ->
                MediaPlayer.Equalizer.getBandFrequency(idx)
            }
            _uiState.update { state ->
                state.copy(
                    equalizer = state.equalizer.copy(
                        presetNames = presets,
                        bandFrequenciesHz = freqs,
                        bandLevelsDb = if (state.equalizer.bandLevelsDb.size == bandCount) {
                            state.equalizer.bandLevelsDb
                        } else {
                            List(bandCount) { 0f }
                        }
                    )
                )
            }
        }
    }

    private fun restoreStandardFileDescriptors() {
        runCatching {
            val devNull = Os.open("/dev/null", OsConstants.O_WRONLY, 0)
            try {
                Os.dup2(devNull, OsConstants.STDOUT_FILENO)
                Os.dup2(devNull, OsConstants.STDERR_FILENO)
            } finally {
                Os.close(devNull)
            }
        }
    }

    private fun initMediaSession() {
        val sessionIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_OPEN_PLAYER
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            100,
            sessionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSessionCompat(this, "VidPlayMediaSession").apply {
            setSessionActivity(contentPendingIntent)
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = resume()
                override fun onPause() = pause()
                override fun onSkipToNext() = playNext()
                override fun onSkipToPrevious() = playPrevious()
                override fun onSeekTo(pos: Long) = seekTo(pos)
                override fun onFastForward() = seekBy(10_000L)
                override fun onRewind() = seekBy(-10_000L)
                override fun onStop() = stopPlaybackAndService()
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        MediaButtonReceiver.handleIntent(mediaSession, intent)

        when (intent?.action) {
            ACTION_PLAY_PAUSE -> togglePlayPause()
            ACTION_PAUSE -> pause()
            ACTION_PLAY -> resume()
            ACTION_NEXT -> playNext()
            ACTION_PREV -> playPrevious()
            ACTION_REWIND -> seekBy(-10_000L)
            ACTION_FORWARD -> seekBy(10_000L)
            ACTION_STOP -> {
                stopPlaybackAndService()
                return START_NOT_STICKY
            }
        }

        if (_uiState.value.hasActiveSession) {
            startForegroundSafely()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = binder

    /**
     * Attaches [VLCVideoLayout] using TextureView (4th arg = true) so frame screenshots
     * via TextureView.getBitmap() and smooth PiP/popup rendering both work cleanly.
     */
    fun attachVideoView(layout: VLCVideoLayout) {
        if (attachedLayout === layout) return
        if (attachedLayout != null) {
            runCatching { mediaPlayer.detachViews() }
        }
        attachedLayout = layout
        mediaPlayer.attachViews(layout, null, true, true)
        applyAspectRatio(_uiState.value.aspectRatioMode)
        if (_uiState.value.audioOnlyMode) {
            runCatching { mediaPlayer.videoTrack = -1 }
        }
    }

    fun detachVideoView(layout: VLCVideoLayout) {
        if (attachedLayout === layout) {
            runCatching { mediaPlayer.detachViews() }
            attachedLayout = null
        }
    }

    fun playPlaylist(
        items: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long = 0L,
        savedSubtitleUri: String? = null,
        savedSubtitleDelayUs: Long = 0L,
        savedSpeed: Float = 1.0f,
        shuffle: Boolean? = null,
        repeat: RepeatMode? = null,
        audioOnly: Boolean = false
    ) {
        if (items.isEmpty() || startIndex !in items.indices) return
        val item = items[startIndex]

        saveCurrentProgressSync()
        savedVideoTrackId = -1

        _uiState.update { state ->
            state.copy(
                playlist = items,
                currentIndex = startIndex,
                currentItem = item,
                playbackSpeed = savedSpeed.coerceIn(0.25f, 4.0f),
                externalSubtitleUri = savedSubtitleUri,
                subtitleDelayUs = savedSubtitleDelayUs,
                errorMessage = null,
                usingSoftwareFallback = false,
                hasActiveSession = true,
                currentPositionMs = startPositionMs,
                durationMs = item.durationMs,
                audioOnlyMode = audioOnly || item.isAudio,
                shuffleEnabled = shuffle ?: state.shuffleEnabled,
                repeatMode = repeat ?: state.repeatMode
            )
        }

        loadAndPlayItem(
            item = item,
            startPositionMs = startPositionMs,
            subtitleUri = savedSubtitleUri,
            subtitleDelayUs = savedSubtitleDelayUs,
            speed = savedSpeed,
            useHardware = _uiState.value.hardwareDecodingEnabled,
            isRetry = false
        )
        if (audioOnly && !item.isAudio) {
            serviceScope.launch {
                delay(150L)
                runCatching {
                    val activeTrack = mediaPlayer.videoTrack
                    if (activeTrack >= 0) savedVideoTrackId = activeTrack
                    mediaPlayer.videoTrack = -1
                }
            }
        }
    }

    private fun loadAndPlayItem(
        item: MediaItem,
        startPositionMs: Long,
        subtitleUri: String?,
        subtitleDelayUs: Long,
        speed: Float,
        useHardware: Boolean,
        isRetry: Boolean
    ) {
        pendingSeekMs = startPositionMs.coerceAtLeast(0L)
        pendingSubtitleUri = subtitleUri
        pendingSubtitleDelayUs = subtitleDelayUs
        retriedWithSoftware = isRetry
        hasStartedPlaybackForCurrent = false

        closeActivePfd()
        runCatching { mediaPlayer.stop() }

        val media = createVlcMedia(item, useHardware)
        if (media == null) {
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Unable to open media source."
                )
            }
            return
        }

        mediaPlayer.media = media
        media.release()

        mediaPlayer.rate = speed.coerceIn(0.25f, 4.0f)
        mediaPlayer.volume = _uiState.value.volumeBoostPercent.coerceIn(0, _uiState.value.volumeBoostLimitPercent)
        applyEqualizerFromState()

        if (requestAudioFocus()) {
            registerNoisyReceiver()
            acquireWakeLock()
            mediaPlayer.play()
        } else {
            _uiState.update { it.copy(errorMessage = "Audio focus denied by another app.") }
        }

        loadArtAndAutoSubtitle(item, subtitleUri)
        startForegroundSafely()
        startPositionTicker()
        updateMediaSessionState()
        popupController.update(_uiState.value)
    }

    private fun createVlcMedia(item: MediaItem, useHardware: Boolean): Media? {
        val uri = item.uri
        val scheme = uri.scheme?.lowercase() ?: ""
        val media = when {
            item.isNetworkStream || scheme in setOf("http", "https", "rtsp", "rtmp", "udp", "mms") -> {
                Media(libVLC, uri)
            }
            scheme == "content" -> {
                val pfd = runCatching { contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
                if (pfd != null) {
                    activePfd = pfd
                    Media(libVLC, pfd.fileDescriptor)
                } else {
                    Media(libVLC, uri)
                }
            }
            !item.filePath.isNullOrBlank() && File(item.filePath).canRead() -> {
                Media(libVLC, item.filePath)
            }
            else -> {
                Media(libVLC, uri)
            }
        }
        media.setHWDecoderEnabled(useHardware, false)
        return media
    }

    private fun loadArtAndAutoSubtitle(item: MediaItem, explicitSubtitleUri: String?) {
        val app = application as VidPlayApplication
        serviceScope.launch {
            currentArtBitmap = app.thumbnailManager.loadThumbnail(item) ?: fallbackLogoBitmap
            updateMediaSessionMetadata(item)
            updateNotification()
        }
        if (_uiState.value.autoLoadSrt && explicitSubtitleUri == null && !item.isAudio && !item.isNetworkStream) {
            serviceScope.launch {
                val matched = app.mediaLibraryRepository.findMatchingSubtitleUri(item)
                if (matched != null && _uiState.value.currentItem?.uriString == item.uriString) {
                    attachExternalSubtitle(matched)
                }
            }
        }
    }

    fun togglePlayPause() {
        if (_uiState.value.isPlaying) pause() else resume()
    }

    fun pause() {
        pausedByFocusLoss = false
        if (mediaPlayer.isPlaying) {
            mediaPlayer.pause()
        }
        releaseWakeLock()
        saveCurrentProgressAsync()
        _uiState.update { it.copy(isPlaying = false, isPaused = true) }
        updateMediaSessionState()
        updateNotification()
        popupController.update(_uiState.value)
    }

    fun resume() {
        if (!_uiState.value.hasActiveSession) return
        if (_uiState.value.errorMessage != null) {
            val item = _uiState.value.currentItem ?: return
            loadAndPlayItem(
                item = item,
                startPositionMs = _uiState.value.currentPositionMs,
                subtitleUri = _uiState.value.externalSubtitleUri,
                subtitleDelayUs = _uiState.value.subtitleDelayUs,
                speed = _uiState.value.playbackSpeed,
                useHardware = !_uiState.value.usingSoftwareFallback && _uiState.value.hardwareDecodingEnabled,
                isRetry = _uiState.value.usingSoftwareFallback
            )
            return
        }
        if (requestAudioFocus()) {
            registerNoisyReceiver()
            acquireWakeLock()
            if (!mediaPlayer.isPlaying) {
                mediaPlayer.play()
            }
            _uiState.update { it.copy(isPlaying = true, isPaused = false, errorMessage = null) }
            startForegroundSafely()
            updateMediaSessionState()
            updateNotification()
            popupController.update(_uiState.value)
        }
    }

    fun seekTo(positionMs: Long) {
        val dur = _uiState.value.durationMs
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        if (mediaPlayer.length > 0L) {
            mediaPlayer.time = clamped
        } else {
            pendingSeekMs = clamped
        }
        _uiState.update { it.copy(currentPositionMs = clamped) }
        updateMediaSessionState()
        popupController.update(_uiState.value)
    }

    fun seekBy(deltaMs: Long) {
        val current = mediaPlayer.time.takeIf { it >= 0 } ?: _uiState.value.currentPositionMs
        seekTo(current + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 4.0f)
        mediaPlayer.rate = clamped
        _uiState.update { it.copy(playbackSpeed = clamped) }
        updateMediaSessionState()
    }

    fun setAspectRatioMode(mode: AspectRatioMode) {
        applyAspectRatio(mode)
        _uiState.update { it.copy(aspectRatioMode = mode) }
    }

    private fun applyAspectRatio(mode: AspectRatioMode) {
        when (mode) {
            AspectRatioMode.BEST_FIT -> mediaPlayer.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT
            AspectRatioMode.FIT_SCREEN -> mediaPlayer.videoScale = MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
            AspectRatioMode.FILL -> mediaPlayer.videoScale = MediaPlayer.ScaleType.SURFACE_FILL
            AspectRatioMode.RATIO_16_9 -> mediaPlayer.videoScale = MediaPlayer.ScaleType.SURFACE_16_9
            AspectRatioMode.RATIO_4_3 -> mediaPlayer.videoScale = MediaPlayer.ScaleType.SURFACE_4_3
            AspectRatioMode.ORIGINAL -> mediaPlayer.videoScale = MediaPlayer.ScaleType.SURFACE_ORIGINAL
        }
    }

    // Equalizer & Volume Boost (0..limit%)
    fun setVolumeBoostPercent(percent: Int) {
        val clamped = percent.coerceIn(0, _uiState.value.volumeBoostLimitPercent)
        mediaPlayer.volume = clamped
        _uiState.update { it.copy(volumeBoostPercent = clamped) }
        serviceScope.launch {
            (application as VidPlayApplication).preferencesRepository.setVolumeBoostPercent(clamped)
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        _uiState.update { it.copy(equalizer = it.equalizer.copy(enabled = enabled)) }
        applyEqualizerFromState()
        persistEqualizer()
    }

    fun selectEqualizerPreset(presetIndex: Int) {
        val presetEq = runCatching { MediaPlayer.Equalizer.createFromPreset(presetIndex) }.getOrNull() ?: return
        val bandCount = _uiState.value.equalizer.bandFrequenciesHz.size
        val levels = List(bandCount) { i -> presetEq.getAmp(i) }
        val preAmp = presetEq.preAmp
        _uiState.update { state ->
            state.copy(
                equalizer = state.equalizer.copy(
                    enabled = true,
                    presetIndex = presetIndex,
                    preAmpDb = preAmp,
                    bandLevelsDb = levels
                )
            )
        }
        activeEqualizer = presetEq
        mediaPlayer.setEqualizer(presetEq)
        persistEqualizer()
    }

    fun setEqualizerPreAmp(preAmpDb: Float) {
        val clamped = preAmpDb.coerceIn(-20f, 20f)
        _uiState.update {
            it.copy(
                equalizer = it.equalizer.copy(
                    enabled = true,
                    presetIndex = -1,
                    preAmpDb = clamped
                )
            )
        }
        applyEqualizerFromState()
        persistEqualizer()
    }

    fun setEqualizerBand(bandIndex: Int, ampDb: Float) {
        val clamped = ampDb.coerceIn(-20f, 20f)
        val current = _uiState.value.equalizer.bandLevelsDb.toMutableList()
        if (bandIndex !in current.indices) return
        current[bandIndex] = clamped
        _uiState.update {
            it.copy(
                equalizer = it.equalizer.copy(
                    enabled = true,
                    presetIndex = -1,
                    bandLevelsDb = current
                )
            )
        }
        applyEqualizerFromState()
        persistEqualizer()
    }

    private fun applyEqualizerFromState() {
        val eqState = _uiState.value.equalizer
        if (!eqState.enabled) {
            mediaPlayer.setEqualizer(null)
            return
        }
        val eq = activeEqualizer ?: MediaPlayer.Equalizer.create().also { activeEqualizer = it }
        eq.preAmp = eqState.preAmpDb.coerceIn(-20f, 20f)
        eqState.bandLevelsDb.forEachIndexed { idx, amp ->
            eq.setAmp(idx, amp.coerceIn(-20f, 20f))
        }
        mediaPlayer.setEqualizer(eq)
    }

    private fun persistEqualizer() {
        val eq = _uiState.value.equalizer
        serviceScope.launch {
            (application as VidPlayApplication).preferencesRepository.setEqualizerConfig(
                enabled = eq.enabled,
                presetIndex = eq.presetIndex,
                preAmp = eq.preAmpDb,
                bands = eq.bandLevelsDb
            )
        }
    }

    // Sleep Timer
    fun setSleepTimer(mode: SleepTimerMode, customMinutes: Int = 0) {
        sleepTimerJob?.cancel()
        val durationMs = when (mode) {
            SleepTimerMode.OFF -> 0L
            SleepTimerMode.MINUTES_15 -> 15L * 60_000L
            SleepTimerMode.MINUTES_30 -> 30L * 60_000L
            SleepTimerMode.MINUTES_45 -> 45L * 60_000L
            SleepTimerMode.MINUTES_60 -> 60L * 60_000L
            SleepTimerMode.CUSTOM -> customMinutes.coerceIn(1, 360) * 60_000L
            SleepTimerMode.END_OF_VIDEO -> 0L
        }
        _uiState.update {
            it.copy(sleepTimerMode = mode, sleepTimerRemainingMs = durationMs)
        }
        if (durationMs > 0L) {
            sleepTimerJob = serviceScope.launch {
                var remaining = durationMs
                while (isActive && remaining > 0L) {
                    delay(1000L)
                    remaining = (remaining - 1000L).coerceAtLeast(0L)
                    _uiState.update { it.copy(sleepTimerRemainingMs = remaining) }
                }
                if (isActive && _uiState.value.sleepTimerMode != SleepTimerMode.OFF) {
                    pause()
                    _uiState.update {
                        it.copy(sleepTimerMode = SleepTimerMode.OFF, sleepTimerRemainingMs = 0L)
                    }
                }
            }
        }
    }

    // Shuffle & Repeat
    fun toggleShuffle() {
        _uiState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        val modes = RepeatMode.entries
        val next = modes[(modes.indexOf(_uiState.value.repeatMode) + 1) % modes.size]
        _uiState.update { it.copy(repeatMode = next) }
    }

    // Audio-Only Mode
    fun setAudioOnlyMode(enabled: Boolean) {
        val current = _uiState.value
        if (current.currentItem?.isAudio == true) return
        if (enabled == current.audioOnlyMode) return

        if (enabled) {
            val activeTrack = mediaPlayer.videoTrack
            if (activeTrack >= 0) {
                savedVideoTrackId = activeTrack
            }
            mediaPlayer.videoTrack = -1
            _uiState.update { it.copy(audioOnlyMode = true) }
        } else {
            val targetTrack = savedVideoTrackId.takeIf { it >= 0 }
                ?: mediaPlayer.videoTracks?.firstOrNull { it.id >= 0 }?.id
                ?: -1
            if (targetTrack >= 0) {
                mediaPlayer.videoTrack = targetTrack
            }
            mediaPlayer.updateVideoSurfaces()
            _uiState.update { it.copy(audioOnlyMode = false) }
        }
    }

    // Screenshot (TextureView -> configured screenshot folder)
    fun captureScreenshot(onResult: (Boolean, String) -> Unit) {
        val layout = attachedLayout
        val textureView = layout?.let { findTextureView(it) }
        val bitmap = textureView?.bitmap
        if (bitmap == null) {
            onResult(false, "No active video frame available to capture.")
            return
        }
        val targetFolder = _uiState.value.screenshotFolder.trim().trim('/').ifBlank { "Pictures/vidPlay" }
        serviceScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                saveScreenshotBitmap(bitmap, targetFolder)
            }
            if (savedPath != null) {
                onResult(true, "Saved to $targetFolder")
            } else {
                onResult(false, "Failed to save screenshot.")
            }
        }
    }

    private fun findTextureView(view: View): TextureView? {
        if (view is TextureView && view.isAvailable) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findTextureView(view.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    private fun saveScreenshotBitmap(bitmap: Bitmap, targetFolder: String): String? {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "vidPlay_$stamp.png"
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, targetFolder)
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: return null
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
                uri.toString()
            } else {
                @Suppress("DEPRECATION")
                val root = Environment.getExternalStorageDirectory()
                val outDir = File(root, targetFolder).apply { mkdirs() }
                val outFile = File(outDir, fileName)
                FileOutputStream(outFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                MediaScannerConnection.scanFile(this, arrayOf(outFile.absolutePath), arrayOf("image/png"), null)
                outFile.absolutePath
            }
        }.getOrNull()
    }

    // Floating Popup Overlay
    fun enterPopupPlayer(): Boolean {
        if (!Settings.canDrawOverlays(this)) return false
        if (!_uiState.value.hasActiveSession) return false
        _uiState.update { it.copy(isPopupMode = true) }
        popupController.show(_uiState.value)
        return true
    }

    fun exitPopupPlayer(openFullscreen: Boolean) {
        popupController.dismiss()
        _uiState.update { it.copy(isPopupMode = false) }
        if (openFullscreen) {
            val intent = Intent(this, MainActivity::class.java).apply {
                action = ACTION_OPEN_PLAYER
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            startActivity(intent)
        }
    }

    fun selectAudioTrack(trackId: Int) {
        mediaPlayer.audioTrack = trackId
        refreshTracks()
    }

    fun selectSubtitleTrack(trackId: Int) {
        mediaPlayer.spuTrack = trackId
        refreshTracks()
    }

    fun attachExternalSubtitle(uriString: String) {
        val uri = Uri.parse(uriString)
        val added = mediaPlayer.addSlave(IMedia.Slave.Type.Subtitle, uri, true)
        if (added) {
            _uiState.update { it.copy(externalSubtitleUri = uriString) }
            serviceScope.launch {
                delay(250L)
                refreshTracks()
            }
        }
    }

    fun setSubtitleDelayUs(delayUs: Long) {
        val clamped = delayUs.coerceIn(-30_000_000L, 30_000_000L)
        mediaPlayer.spuDelay = clamped
        _uiState.update { it.copy(subtitleDelayUs = clamped) }
    }

    fun setSubtitleSizePreset(preset: SubtitleSizePreset) {
        val currentState = _uiState.value
        if (currentState.subtitleSizePreset == preset) return
        _uiState.update { it.copy(subtitleSizePreset = preset) }
        serviceScope.launch {
            (application as VidPlayApplication).preferencesRepository.setSubtitleSize(preset)
        }
        val item = currentState.currentItem ?: return
        val resumeAt = mediaPlayer.time.takeIf { it > 0L } ?: currentState.currentPositionMs
        val wasPlaying = currentState.isPlaying
        recreateVlcAndReload(
            subSize = preset,
            item = item,
            resumeAtMs = resumeAt,
            shouldPlay = wasPlaying,
            hwDecode = !currentState.usingSoftwareFallback && currentState.hardwareDecodingEnabled
        )
    }

    fun setHardwareDecoding(enabled: Boolean) {
        val currentState = _uiState.value
        _uiState.update { it.copy(hardwareDecodingEnabled = enabled, usingSoftwareFallback = !enabled) }
        serviceScope.launch {
            (application as VidPlayApplication).preferencesRepository.setHardwareDecoding(enabled)
        }
        val item = currentState.currentItem ?: return
        val resumeAt = mediaPlayer.time.takeIf { it > 0L } ?: currentState.currentPositionMs
        loadAndPlayItem(
            item = item,
            startPositionMs = resumeAt,
            subtitleUri = currentState.externalSubtitleUri,
            subtitleDelayUs = currentState.subtitleDelayUs,
            speed = currentState.playbackSpeed,
            useHardware = enabled,
            isRetry = !enabled
        )
    }

    private fun recreateVlcAndReload(
        subSize: SubtitleSizePreset,
        item: MediaItem,
        resumeAtMs: Long,
        shouldPlay: Boolean,
        hwDecode: Boolean
    ) {
        val layout = attachedLayout
        if (layout != null) {
            runCatching { mediaPlayer.detachViews() }
        }
        runCatching {
            mediaPlayer.setEventListener(null)
            mediaPlayer.stop()
            mediaPlayer.release()
            libVLC.release()
        }
        initVlc(subSize)
        if (layout != null) {
            mediaPlayer.attachViews(layout, null, true, true)
            applyAspectRatio(_uiState.value.aspectRatioMode)
        }
        loadAndPlayItem(
            item = item,
            startPositionMs = resumeAtMs,
            subtitleUri = _uiState.value.externalSubtitleUri,
            subtitleDelayUs = _uiState.value.subtitleDelayUs,
            speed = _uiState.value.playbackSpeed,
            useHardware = hwDecode,
            isRetry = _uiState.value.usingSoftwareFallback
        )
        if (!shouldPlay) {
            serviceScope.launch {
                delay(200L)
                pause()
            }
        }
    }

    fun playNext() {
        val state = _uiState.value
        if (state.playlist.isEmpty()) return
        val nextIdx = when {
            state.playlist.size == 1 && state.repeatMode == RepeatMode.ALL -> 0
            state.shuffleEnabled && state.playlist.size > 1 -> {
                var r = Random.nextInt(state.playlist.size)
                if (r == state.currentIndex) r = (r + 1) % state.playlist.size
                r
            }
            state.currentIndex + 1 in state.playlist.indices -> state.currentIndex + 1
            state.repeatMode == RepeatMode.ALL -> 0
            else -> return
        }
        playPlaylist(state.playlist, nextIdx, startPositionMs = 0L)
    }

    fun playPrevious() {
        val state = _uiState.value
        if (state.playlist.isEmpty()) return
        val currentPos = mediaPlayer.time.takeIf { it >= 0 } ?: state.currentPositionMs
        if (currentPos > 4000L || state.playlist.size <= 1) {
            seekTo(0L)
            return
        }
        val prevIdx = when {
            state.currentIndex - 1 >= 0 -> state.currentIndex - 1
            state.repeatMode == RepeatMode.ALL -> state.playlist.lastIndex
            else -> {
                seekTo(0L)
                return
            }
        }
        playPlaylist(state.playlist, prevIdx, startPositionMs = 0L)
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun stopPlaybackAndService() {
        popupController.dismiss()
        sleepTimerJob?.cancel()
        saveCurrentProgressSync()
        positionTickerJob?.cancel()
        releaseWakeLock()
        runCatching { mediaPlayer.stop() }
        closeActivePfd()
        abandonAudioFocus()
        unregisterNoisyReceiver()
        mediaSession.isActive = false
        _uiState.value = PlaybackUiState(
            hardwareDecodingEnabled = _uiState.value.hardwareDecodingEnabled,
            subtitleSizePreset = _uiState.value.subtitleSizePreset,
            volumeBoostPercent = _uiState.value.volumeBoostPercent,
            equalizer = _uiState.value.equalizer
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun handleVlcEvent(event: MediaPlayer.Event) {
        when (event.type) {
            MediaPlayer.Event.Opening -> {
                _uiState.update { it.copy(isBuffering = true, bufferingPercent = 0f, errorMessage = null) }
            }
            MediaPlayer.Event.Buffering -> {
                val pct = event.buffering
                _uiState.update {
                    it.copy(
                        isBuffering = pct < 100f,
                        bufferingPercent = pct
                    )
                }
            }
            MediaPlayer.Event.Playing -> {
                hasStartedPlaybackForCurrent = true
                if (pendingSeekMs > 0L) {
                    val target = pendingSeekMs
                    pendingSeekMs = 0L
                    mediaPlayer.time = target
                }
                pendingSubtitleUri?.let { subUri ->
                    pendingSubtitleUri = null
                    mediaPlayer.addSlave(IMedia.Slave.Type.Subtitle, Uri.parse(subUri), true)
                }
                if (pendingSubtitleDelayUs != 0L) {
                    val d = pendingSubtitleDelayUs
                    pendingSubtitleDelayUs = 0L
                    mediaPlayer.spuDelay = d
                }
                mediaPlayer.volume = _uiState.value.volumeBoostPercent.coerceIn(0, _uiState.value.volumeBoostLimitPercent)
                applyEqualizerFromState()
                _uiState.update {
                    it.copy(
                        isPlaying = true,
                        isPaused = false,
                        isBuffering = false,
                        durationMs = mediaPlayer.length.takeIf { len -> len > 0L } ?: it.durationMs,
                        errorMessage = null
                    )
                }
                refreshTracks()
                updateMediaSessionMetadata(_uiState.value.currentItem)
                updateMediaSessionState()
                updateNotification()
                popupController.update(_uiState.value)
            }
            MediaPlayer.Event.Paused -> {
                _uiState.update { it.copy(isPlaying = false, isPaused = true, isBuffering = false) }
                updateMediaSessionState()
                updateNotification()
                popupController.update(_uiState.value)
            }
            MediaPlayer.Event.Stopped -> {
                _uiState.update { it.copy(isPlaying = false, isBuffering = false) }
                updateMediaSessionState()
                popupController.update(_uiState.value)
            }
            MediaPlayer.Event.TimeChanged -> {
                val time = event.timeChanged
                val length = mediaPlayer.length.takeIf { it > 0L } ?: _uiState.value.durationMs
                _uiState.update { it.copy(currentPositionMs = time, durationMs = length) }
                popupController.update(_uiState.value)
            }
            MediaPlayer.Event.LengthChanged -> {
                val length = event.lengthChanged
                if (length > 0L) {
                    _uiState.update { it.copy(durationMs = length) }
                    updateMediaSessionMetadata(_uiState.value.currentItem)
                }
            }
            MediaPlayer.Event.Vout -> {
                if (event.voutCount > 0) {
                    mediaPlayer.currentVideoTrack?.let { videoTrack ->
                        _uiState.update {
                            it.copy(
                                videoWidth = videoTrack.width,
                                videoHeight = videoTrack.height
                            )
                        }
                    }
                    refreshTracks()
                }
            }
            MediaPlayer.Event.ESAdded,
            MediaPlayer.Event.ESDeleted,
            MediaPlayer.Event.ESSelected -> refreshTracks()
            MediaPlayer.Event.EndReached -> {
                val finishedItem = _uiState.value.currentItem
                if (finishedItem != null) {
                    serviceScope.launch {
                        (application as VidPlayApplication).playbackHistoryRepository.clearProgress(finishedItem.mediaKey)
                    }
                }
                val state = _uiState.value
                if (state.sleepTimerMode == SleepTimerMode.END_OF_VIDEO) {
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            isPaused = true,
                            currentPositionMs = 0L,
                            sleepTimerMode = SleepTimerMode.OFF,
                            sleepTimerRemainingMs = 0L
                        )
                    }
                    releaseWakeLock()
                    updateMediaSessionState()
                    updateNotification()
                    popupController.update(_uiState.value)
                    return
                }
                if (state.repeatMode == RepeatMode.ONE && finishedItem != null) {
                    playPlaylist(state.playlist, state.currentIndex, startPositionMs = 0L)
                    return
                }
                if (state.hasNext) {
                    serviceScope.launch {
                        val prefs = (application as VidPlayApplication).preferencesRepository.preferencesFlow.first()
                        if (prefs.autoPlayNext || state.repeatMode == RepeatMode.ALL) {
                            playNext()
                        } else {
                            _uiState.update { it.copy(isPlaying = false, isPaused = true, currentPositionMs = 0L) }
                            releaseWakeLock()
                            updateMediaSessionState()
                            updateNotification()
                            popupController.update(_uiState.value)
                        }
                    }
                } else {
                    _uiState.update { it.copy(isPlaying = false, isPaused = true, currentPositionMs = 0L) }
                    releaseWakeLock()
                    updateMediaSessionState()
                    updateNotification()
                    popupController.update(_uiState.value)
                }
            }
            MediaPlayer.Event.EncounteredError -> {
                val current = _uiState.value.currentItem
                if (current != null && !retriedWithSoftware && _uiState.value.hardwareDecodingEnabled && !hasStartedPlaybackForCurrent) {
                    _uiState.update { it.copy(usingSoftwareFallback = true) }
                    loadAndPlayItem(
                        item = current,
                        startPositionMs = _uiState.value.currentPositionMs,
                        subtitleUri = _uiState.value.externalSubtitleUri,
                        subtitleDelayUs = _uiState.value.subtitleDelayUs,
                        speed = _uiState.value.playbackSpeed,
                        useHardware = false,
                        isRetry = true
                    )
                } else {
                    val msg = if (current?.isNetworkStream == true) {
                        "Stream connection failed. Verify the URL or network connection."
                    } else {
                        "Playback error: unable to decode this media file."
                    }
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = msg
                        )
                    }
                    releaseWakeLock()
                    updateMediaSessionState()
                    updateNotification()
                    popupController.update(_uiState.value)
                }
            }
        }
    }

    private fun refreshTracks() {
        val currentAudio = mediaPlayer.audioTrack
        val audioList = mediaPlayer.audioTracks?.map { desc ->
            TrackOption(
                id = desc.id,
                name = desc.name ?: "Audio ${desc.id}",
                isSelected = desc.id == currentAudio
            )
        }.orEmpty()

        val currentSpu = mediaPlayer.spuTrack
        val spuList = mediaPlayer.spuTracks?.map { desc ->
            TrackOption(
                id = desc.id,
                name = desc.name ?: "Subtitle ${desc.id}",
                isSelected = desc.id == currentSpu
            )
        }.orEmpty()

        _uiState.update {
            it.copy(
                audioTracks = audioList,
                subtitleTracks = spuList
            )
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = serviceScope.launch {
            while (isActive) {
                delay(300L)
                if (_uiState.value.isPlaying) {
                    val time = mediaPlayer.time
                    val dur = mediaPlayer.length
                    if (time >= 0L) {
                        _uiState.update { state ->
                            state.copy(
                                currentPositionMs = time,
                                durationMs = if (dur > 0L) dur else state.durationMs
                            )
                        }
                        popupController.update(_uiState.value)
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastProgressSaveMs >= 2500L) {
                        lastProgressSaveMs = now
                        saveCurrentProgressAsync()
                    }
                }
            }
        }
    }

    private fun saveCurrentProgressAsync() {
        val state = _uiState.value
        val item = state.currentItem ?: return
        if (item.isNetworkStream) return
        val pos = state.currentPositionMs
        val dur = state.durationMs
        if (pos < 2000L) return

        val app = application as VidPlayApplication
        serviceScope.launch(Dispatchers.IO) {
            app.playbackHistoryRepository.saveProgress(
                PlaybackProgressEntity(
                    mediaKey = item.mediaKey,
                    uriString = item.uriString,
                    title = item.title,
                    positionMs = pos,
                    durationMs = dur,
                    subtitleUri = state.externalSubtitleUri,
                    subtitleDelayUs = state.subtitleDelayUs,
                    subtitleSizeOrdinal = state.subtitleSizePreset.ordinal,
                    playbackSpeed = state.playbackSpeed,
                    lastPlayedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    private fun saveCurrentProgressSync() {
        val state = _uiState.value
        val item = state.currentItem ?: return
        if (item.isNetworkStream) return
        val pos = mediaPlayer.time.takeIf { it >= 0L } ?: state.currentPositionMs
        if (pos < 2000L) return
        val app = application as VidPlayApplication
        serviceScope.launch(Dispatchers.IO) {
            app.playbackHistoryRepository.saveProgress(
                PlaybackProgressEntity(
                    mediaKey = item.mediaKey,
                    uriString = item.uriString,
                    title = item.title,
                    positionMs = pos,
                    durationMs = state.durationMs,
                    subtitleUri = state.externalSubtitleUri,
                    subtitleDelayUs = state.subtitleDelayUs,
                    subtitleSizeOrdinal = state.subtitleSizePreset.ordinal,
                    playbackSpeed = state.playbackSpeed,
                    lastPlayedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(4 * 60 * 60 * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
    }

    private fun requestAudioFocus(): Boolean {
        if (hasAudioFocus) return true
        val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(
                    if (_uiState.value.currentItem?.isAudio == true || _uiState.value.audioOnlyMode) {
                        AudioAttributes.CONTENT_TYPE_MUSIC
                    } else {
                        AudioAttributes.CONTENT_TYPE_MOVIE
                    }
                )
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(this)
                .build()
            audioFocusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                this,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
        hasAudioFocus = (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        return hasAudioFocus
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(this)
        }
        hasAudioFocus = false
    }

    override fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                mediaPlayer.volume = _uiState.value.volumeBoostPercent.coerceIn(0, _uiState.value.volumeBoostLimitPercent)
                if (pausedByFocusLoss) {
                    pausedByFocusLoss = false
                    resume()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (_uiState.value.isPlaying) {
                    pausedByFocusLoss = true
                    if (mediaPlayer.isPlaying) mediaPlayer.pause()
                    _uiState.update { it.copy(isPlaying = false, isPaused = true) }
                    updateMediaSessionState()
                    updateNotification()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                mediaPlayer.volume = (_uiState.value.volumeBoostPercent * 0.3f).toInt().coerceAtLeast(15)
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                pausedByFocusLoss = false
                pause()
            }
        }
    }

    private fun registerNoisyReceiver() {
        if (!noisyReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        }
    }

    private fun unregisterNoisyReceiver() {
        if (noisyReceiverRegistered) {
            runCatching { unregisterReceiver(noisyReceiver) }
            noisyReceiverRegistered = false
        }
    }

    private fun updateMediaSessionMetadata(item: MediaItem?) {
        if (item == null) return
        val meta = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, item.title)
            .putString(
                MediaMetadataCompat.METADATA_KEY_ARTIST,
                item.artist ?: item.folderName
            )
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, _uiState.value.durationMs)
            .apply {
                currentArtBitmap?.let { putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it) }
            }
            .build()
        mediaSession.setMetadata(meta)
    }

    private fun updateMediaSessionState() {
        val state = _uiState.value
        val pbState = when {
            state.isBuffering -> PlaybackStateCompat.STATE_BUFFERING
            state.isPlaying -> PlaybackStateCompat.STATE_PLAYING
            state.isPaused -> PlaybackStateCompat.STATE_PAUSED
            else -> PlaybackStateCompat.STATE_STOPPED
        }
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_FAST_FORWARD or
            PlaybackStateCompat.ACTION_REWIND or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_STOP

        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(pbState, state.currentPositionMs, state.playbackSpeed)
                .build()
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun startForegroundSafely() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        if (_uiState.value.hasActiveSession) {
            notificationManager.notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun buildNotification(): Notification {
        val state = _uiState.value
        val item = state.currentItem

        val contentIntent = PendingIntent.getActivity(
            this,
            101,
            Intent(this, MainActivity::class.java).apply {
                action = ACTION_OPEN_PLAYER
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = serviceActionIntent(ACTION_PREV, 201)
        val playPauseIntent = serviceActionIntent(ACTION_PLAY_PAUSE, 202)
        val nextIntent = serviceActionIntent(ACTION_NEXT, 203)
        val stopIntent = serviceActionIntent(ACTION_STOP, 204)

        val playPauseIcon = if (state.isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val playPauseLabel = if (state.isPlaying) "Pause" else "Play"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_play)
            .setContentTitle(item?.title ?: getString(R.string.app_name))
            .setContentText(
                if (state.audioOnlyMode) "Audio-only • ${item?.folderName ?: "vidPlay"}"
                else item?.artist ?: item?.folderName ?: "vidPlay"
            )
            .setLargeIcon(currentArtBitmap ?: fallbackLogoBitmap)
            .setContentIntent(contentIntent)
            .setDeleteIntent(stopIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(state.isPlaying)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevIntent)
            .addAction(playPauseIcon, playPauseLabel, playPauseIntent)
            .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun serviceActionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, PlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun closeActivePfd() {
        runCatching { activePfd?.close() }
        activePfd = null
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!_uiState.value.isPlaying) {
            stopPlaybackAndService()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        popupController.dismiss()
        sleepTimerJob?.cancel()
        saveCurrentProgressSync()
        positionTickerJob?.cancel()
        releaseWakeLock()
        unregisterNoisyReceiver()
        abandonAudioFocus()
        runCatching {
            if (attachedLayout != null) {
                mediaPlayer.detachViews()
                attachedLayout = null
            }
            mediaPlayer.setEventListener(null)
            mediaPlayer.stop()
            mediaPlayer.release()
            libVLC.release()
        }
        closeActivePfd()
        mediaSession.release()
        serviceScope.cancel()
        if (activeService === this) {
            activeService = null
        }
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "vidplay_playback"
        const val NOTIFICATION_ID = 7001

        const val ACTION_OPEN_PLAYER = "com.python.vidplay.ACTION_OPEN_PLAYER"
        const val ACTION_PLAY_PAUSE = "com.python.vidplay.ACTION_PLAY_PAUSE"
        const val ACTION_PLAY = "com.python.vidplay.ACTION_PLAY"
        const val ACTION_PAUSE = "com.python.vidplay.ACTION_PAUSE"
        const val ACTION_NEXT = "com.python.vidplay.ACTION_NEXT"
        const val ACTION_PREV = "com.python.vidplay.ACTION_PREV"
        const val ACTION_REWIND = "com.python.vidplay.ACTION_REWIND"
        const val ACTION_FORWARD = "com.python.vidplay.ACTION_FORWARD"
        const val ACTION_STOP = "com.python.vidplay.ACTION_STOP"

        private val _uiState = MutableStateFlow(PlaybackUiState())
        val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

        @Volatile
        var activeService: PlaybackService? = null
            private set

        fun startAndPlay(
            context: Context,
            items: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long = 0L,
            savedSubtitleUri: String? = null,
            savedSubtitleDelayUs: Long = 0L,
            savedSpeed: Float = 1.0f,
            shuffle: Boolean? = null,
            repeat: RepeatMode? = null,
            audioOnly: Boolean = false
        ) {
            val svc = activeService
            if (svc != null) {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, PlaybackService::class.java)
                )
                svc.playPlaylist(
                    items = items,
                    startIndex = startIndex,
                    startPositionMs = startPositionMs,
                    savedSubtitleUri = savedSubtitleUri,
                    savedSubtitleDelayUs = savedSubtitleDelayUs,
                    savedSpeed = savedSpeed,
                    shuffle = shuffle,
                    repeat = repeat,
                    audioOnly = audioOnly
                )
            } else {
                pendingPlayRequest = PendingPlayRequest(
                    items = items,
                    startIndex = startIndex,
                    startPositionMs = startPositionMs,
                    savedSubtitleUri = savedSubtitleUri,
                    savedSubtitleDelayUs = savedSubtitleDelayUs,
                    savedSpeed = savedSpeed,
                    shuffle = shuffle,
                    repeat = repeat,
                    audioOnly = audioOnly
                )
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, PlaybackService::class.java)
                )
            }
        }

        private data class PendingPlayRequest(
            val items: List<MediaItem>,
            val startIndex: Int,
            val startPositionMs: Long,
            val savedSubtitleUri: String?,
            val savedSubtitleDelayUs: Long,
            val savedSpeed: Float,
            val shuffle: Boolean?,
            val repeat: RepeatMode?,
            val audioOnly: Boolean
        )

        @Volatile
        private var pendingPlayRequest: PendingPlayRequest? = null

        fun consumePendingPlayIfAny(service: PlaybackService) {
            val req = pendingPlayRequest ?: return
            pendingPlayRequest = null
            service.playPlaylist(
                items = req.items,
                startIndex = req.startIndex,
                startPositionMs = req.startPositionMs,
                savedSubtitleUri = req.savedSubtitleUri,
                savedSubtitleDelayUs = req.savedSubtitleDelayUs,
                savedSpeed = req.savedSpeed,
                shuffle = req.shuffle,
                repeat = req.repeat,
                audioOnly = req.audioOnly
            )
        }
    }
}
