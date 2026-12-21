package com.python.vidplay.player

import com.python.vidplay.data.model.AspectRatioMode
import com.python.vidplay.data.model.MediaItem
import com.python.vidplay.data.model.PopupSizePreset
import com.python.vidplay.data.model.RepeatMode
import com.python.vidplay.data.model.SleepTimerMode
import com.python.vidplay.data.model.SubtitleBgPreset
import com.python.vidplay.data.model.SubtitleColorPreset
import com.python.vidplay.data.model.SubtitleSizePreset
import com.python.vidplay.data.model.TrackOption

data class EqualizerState(
    val enabled: Boolean = false,
    val presetIndex: Int = -1,
    val presetNames: List<String> = emptyList(),
    val bandFrequenciesHz: List<Float> = emptyList(),
    val bandLevelsDb: List<Float> = emptyList(),
    val preAmpDb: Float = 0f
)

data class PlaybackUiState(
    val playlist: List<MediaItem> = emptyList(),
    val currentIndex: Int = -1,
    val currentItem: MediaItem? = null,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val isBuffering: Boolean = false,
    val bufferingPercent: Float = 0f,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.BEST_FIT,
    val hardwareDecodingEnabled: Boolean = true,
    val usingSoftwareFallback: Boolean = false,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val externalSubtitleUri: String? = null,
    val subtitleDelayUs: Long = 0L,
    val subtitleSizePreset: SubtitleSizePreset = SubtitleSizePreset.NORMAL,
    val subtitleColorPreset: SubtitleColorPreset = SubtitleColorPreset.WHITE,
    val subtitleBgPreset: SubtitleBgPreset = SubtitleBgPreset.NONE,
    val autoLoadSrt: Boolean = true,
    val defaultAudioLanguage: String = "",
    val errorMessage: String? = null,
    val hasActiveSession: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val equalizer: EqualizerState = EqualizerState(),
    val volumeBoostPercent: Int = 100,
    val volumeBoostLimitPercent: Int = 200,
    val sleepTimerMode: SleepTimerMode = SleepTimerMode.OFF,
    val sleepTimerRemainingMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val audioOnlyMode: Boolean = false,
    val backgroundPlayEnabled: Boolean = true,
    val isPopupMode: Boolean = false,
    val popupSizePreset: PopupSizePreset = PopupSizePreset.MEDIUM,
    val screenshotFolder: String = "Pictures/vidPlay"
) {
    val hasNext: Boolean
        get() = playlist.size > 1 && (shuffleEnabled || repeatMode == RepeatMode.ALL || currentIndex in 0 until (playlist.size - 1))
    val hasPrevious: Boolean
        get() = playlist.size > 1 && (shuffleEnabled || repeatMode == RepeatMode.ALL || currentIndex > 0)
}
