package com.python.vidplay.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "vidplay_prefs")

data class PlayerPreferences(
    // Appearance
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useAdaptiveColor: Boolean = false,
    val viewMode: ViewMode = ViewMode.LIST,
    val sortOption: SortOption = SortOption.DATE_DESC,

    // Player
    val defaultPlaybackSpeed: Float = 1.0f,
    val resumePlayback: Boolean = true,
    val hardwareDecoding: Boolean = true,
    val defaultAspectRatio: AspectRatioMode = AspectRatioMode.BEST_FIT,
    val swipeGesturesEnabled: Boolean = true,
    val swipeSensitivity: Float = 1.0f,
    val doubleTapSkipSeconds: Int = 10,
    val keepScreenOn: Boolean = true,
    val orientationMode: OrientationMode = OrientationMode.AUTO,
    val autoPlayNext: Boolean = true,

    // Subtitles
    val autoLoadSrt: Boolean = true,
    val subtitleSize: SubtitleSizePreset = SubtitleSizePreset.NORMAL,
    val subtitleColor: SubtitleColorPreset = SubtitleColorPreset.WHITE,
    val subtitleBackground: SubtitleBgPreset = SubtitleBgPreset.NONE,
    val defaultSubtitleDelayMs: Int = 0,

    // Audio
    val defaultAudioLanguage: String = "",
    val volumeBoostLimitPercent: Int = 200,
    val audioOnlyDefault: Boolean = false,
    val backgroundPlayEnabled: Boolean = true,
    val eqEnabled: Boolean = false,
    val eqPresetIndex: Int = -1,
    val eqPreAmp: Float = 0f,
    val eqBands: List<Float> = emptyList(),
    val volumeBoostPercent: Int = 100,
    val nightModeEnabled: Boolean = false,
    val nightModeWarmth: Float = 0.45f,

    // Popup and PiP
    val pipEnabled: Boolean = true,
    val popupPlayerEnabled: Boolean = true,
    val popupSize: PopupSizePreset = PopupSizePreset.MEDIUM,

    // Photos and slideshow
    val slideshowIntervalSeconds: Int = 5,
    val slideshowTransition: SlideshowTransition = SlideshowTransition.FADE,
    val slideshowShuffle: Boolean = false,
    val slideshowRepeat: Boolean = true,
    val slideshowMusicEnabled: Boolean = false,

    // Library
    val hiddenFolders: Set<String> = emptySet(),
    val showHiddenFiles: Boolean = false,
    val rescanOnStart: Boolean = true,
    val thumbnailQuality: ThumbnailQuality = ThumbnailQuality.MEDIUM,

    // Privacy and security
    val privatePinHash: String? = null,
    val hidePrivateFromLibrary: Boolean = true,
    val flagSecurePrivate: Boolean = true,

    // Storage
    val screenshotFolder: String = "Pictures/vidPlay",
    val trimmedFolder: String = "Movies/vidPlay",
    val mp3Folder: String = "Music/vidPlay"
)

class PlayerPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_ADAPTIVE_COLOR = booleanPreferencesKey("use_adaptive_color")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SORT_OPTION = stringPreferencesKey("sort_option")

        val DEFAULT_PLAYBACK_SPEED = floatPreferencesKey("default_playback_speed")
        val RESUME_PLAYBACK = booleanPreferencesKey("resume_playback")
        val HARDWARE_DECODING = booleanPreferencesKey("hardware_decoding")
        val DEFAULT_ASPECT_RATIO = stringPreferencesKey("default_aspect_ratio")
        val SWIPE_GESTURES = booleanPreferencesKey("swipe_gestures_enabled")
        val SWIPE_SENSITIVITY = floatPreferencesKey("swipe_sensitivity")
        val DOUBLE_TAP_SKIP_SECONDS = intPreferencesKey("double_tap_skip_seconds")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val ORIENTATION_MODE = stringPreferencesKey("orientation_mode")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")

        val AUTO_LOAD_SRT = booleanPreferencesKey("auto_load_srt")
        val SUBTITLE_SIZE = intPreferencesKey("subtitle_size_ordinal")
        val SUBTITLE_COLOR = stringPreferencesKey("subtitle_color")
        val SUBTITLE_BACKGROUND = stringPreferencesKey("subtitle_background")
        val DEFAULT_SUBTITLE_DELAY_MS = intPreferencesKey("default_subtitle_delay_ms")

        val DEFAULT_AUDIO_LANGUAGE = stringPreferencesKey("default_audio_language")
        val VOLUME_BOOST_LIMIT = intPreferencesKey("volume_boost_limit")
        val AUDIO_ONLY_DEFAULT = booleanPreferencesKey("audio_only_default")
        val BACKGROUND_PLAY_ENABLED = booleanPreferencesKey("background_play_enabled")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_INDEX = intPreferencesKey("eq_preset_index")
        val EQ_PREAMP = floatPreferencesKey("eq_preamp")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val VOLUME_BOOST_PERCENT = intPreferencesKey("volume_boost_percent")
        val NIGHT_MODE_ENABLED = booleanPreferencesKey("night_mode_enabled")
        val NIGHT_MODE_WARMTH = floatPreferencesKey("night_mode_warmth")

        val PIP_ENABLED = booleanPreferencesKey("pip_enabled")
        val POPUP_PLAYER_ENABLED = booleanPreferencesKey("popup_player_enabled")
        val POPUP_SIZE = stringPreferencesKey("popup_size")

        val SLIDESHOW_INTERVAL = intPreferencesKey("slideshow_interval_seconds")
        val SLIDESHOW_TRANSITION = stringPreferencesKey("slideshow_transition")
        val SLIDESHOW_SHUFFLE = booleanPreferencesKey("slideshow_shuffle")
        val SLIDESHOW_REPEAT = booleanPreferencesKey("slideshow_repeat")
        val SLIDESHOW_MUSIC = booleanPreferencesKey("slideshow_music")

        val HIDDEN_FOLDERS = stringSetPreferencesKey("hidden_folders")
        val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        val RESCAN_ON_START = booleanPreferencesKey("rescan_on_start")
        val THUMBNAIL_QUALITY = stringPreferencesKey("thumbnail_quality")

        val PRIVATE_PIN_HASH = stringPreferencesKey("private_pin_hash")
        val HIDE_PRIVATE_FROM_LIBRARY = booleanPreferencesKey("hide_private_from_library")
        val FLAG_SECURE_PRIVATE = booleanPreferencesKey("flag_secure_private")

        val SCREENSHOT_FOLDER = stringPreferencesKey("screenshot_folder")
        val TRIMMED_FOLDER = stringPreferencesKey("trimmed_folder")
        val MP3_FOLDER = stringPreferencesKey("mp3_folder")
    }

    val preferencesFlow: Flow<PlayerPreferences> = context.dataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.SYSTEM
        val viewName = prefs[Keys.VIEW_MODE] ?: ViewMode.LIST.name
        val viewMode = ViewMode.entries.firstOrNull { it.name == viewName } ?: ViewMode.LIST
        val sortName = prefs[Keys.SORT_OPTION] ?: SortOption.DATE_DESC.name
        val sortOption = SortOption.entries.firstOrNull { it.name == sortName } ?: SortOption.DATE_DESC
        val aspectName = prefs[Keys.DEFAULT_ASPECT_RATIO] ?: AspectRatioMode.BEST_FIT.name
        val defaultAspect = AspectRatioMode.entries.firstOrNull { it.name == aspectName } ?: AspectRatioMode.BEST_FIT
        val orientName = prefs[Keys.ORIENTATION_MODE] ?: OrientationMode.AUTO.name
        val orientationMode = OrientationMode.entries.firstOrNull { it.name == orientName } ?: OrientationMode.AUTO
        val subOrdinal = prefs[Keys.SUBTITLE_SIZE] ?: SubtitleSizePreset.NORMAL.ordinal
        val subSize = SubtitleSizePreset.entries.getOrElse(subOrdinal) { SubtitleSizePreset.NORMAL }
        val subColorName = prefs[Keys.SUBTITLE_COLOR] ?: SubtitleColorPreset.WHITE.name
        val subColor = SubtitleColorPreset.entries.firstOrNull { it.name == subColorName } ?: SubtitleColorPreset.WHITE
        val subBgName = prefs[Keys.SUBTITLE_BACKGROUND] ?: SubtitleBgPreset.NONE.name
        val subBg = SubtitleBgPreset.entries.firstOrNull { it.name == subBgName } ?: SubtitleBgPreset.NONE
        val popupName = prefs[Keys.POPUP_SIZE] ?: PopupSizePreset.MEDIUM.name
        val popupSize = PopupSizePreset.entries.firstOrNull { it.name == popupName } ?: PopupSizePreset.MEDIUM
        val transName = prefs[Keys.SLIDESHOW_TRANSITION] ?: SlideshowTransition.FADE.name
        val transition = SlideshowTransition.entries.firstOrNull { it.name == transName } ?: SlideshowTransition.FADE
        val thumbName = prefs[Keys.THUMBNAIL_QUALITY] ?: ThumbnailQuality.MEDIUM.name
        val thumbQuality = ThumbnailQuality.entries.firstOrNull { it.name == thumbName } ?: ThumbnailQuality.MEDIUM
        val boostLimit = (prefs[Keys.VOLUME_BOOST_LIMIT] ?: 200).coerceIn(100, 200)
        val eqBands = prefs[Keys.EQ_BANDS]
            ?.split(',')
            ?.mapNotNull { it.toFloatOrNull() }
            ?: emptyList()

        PlayerPreferences(
            themeMode = themeMode,
            useAdaptiveColor = prefs[Keys.USE_ADAPTIVE_COLOR] ?: false,
            viewMode = viewMode,
            sortOption = sortOption,

            defaultPlaybackSpeed = (prefs[Keys.DEFAULT_PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.25f, 4.0f),
            resumePlayback = prefs[Keys.RESUME_PLAYBACK] ?: true,
            hardwareDecoding = prefs[Keys.HARDWARE_DECODING] ?: true,
            defaultAspectRatio = defaultAspect,
            swipeGesturesEnabled = prefs[Keys.SWIPE_GESTURES] ?: true,
            swipeSensitivity = (prefs[Keys.SWIPE_SENSITIVITY] ?: 1.0f).coerceIn(0.4f, 2.0f),
            doubleTapSkipSeconds = (prefs[Keys.DOUBLE_TAP_SKIP_SECONDS] ?: 10).coerceIn(5, 60),
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            orientationMode = orientationMode,
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,

            autoLoadSrt = prefs[Keys.AUTO_LOAD_SRT] ?: true,
            subtitleSize = subSize,
            subtitleColor = subColor,
            subtitleBackground = subBg,
            defaultSubtitleDelayMs = (prefs[Keys.DEFAULT_SUBTITLE_DELAY_MS] ?: 0).coerceIn(-10_000, 10_000),

            defaultAudioLanguage = prefs[Keys.DEFAULT_AUDIO_LANGUAGE] ?: "",
            volumeBoostLimitPercent = boostLimit,
            audioOnlyDefault = prefs[Keys.AUDIO_ONLY_DEFAULT] ?: false,
            backgroundPlayEnabled = prefs[Keys.BACKGROUND_PLAY_ENABLED] ?: true,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqPresetIndex = prefs[Keys.EQ_PRESET_INDEX] ?: -1,
            eqPreAmp = prefs[Keys.EQ_PREAMP] ?: 0f,
            eqBands = eqBands,
            volumeBoostPercent = (prefs[Keys.VOLUME_BOOST_PERCENT] ?: 100).coerceIn(0, boostLimit),
            nightModeEnabled = prefs[Keys.NIGHT_MODE_ENABLED] ?: false,
            nightModeWarmth = (prefs[Keys.NIGHT_MODE_WARMTH] ?: 0.45f).coerceIn(0.05f, 1f),

            pipEnabled = prefs[Keys.PIP_ENABLED] ?: true,
            popupPlayerEnabled = prefs[Keys.POPUP_PLAYER_ENABLED] ?: true,
            popupSize = popupSize,

            slideshowIntervalSeconds = (prefs[Keys.SLIDESHOW_INTERVAL] ?: 5).coerceIn(2, 30),
            slideshowTransition = transition,
            slideshowShuffle = prefs[Keys.SLIDESHOW_SHUFFLE] ?: false,
            slideshowRepeat = prefs[Keys.SLIDESHOW_REPEAT] ?: true,
            slideshowMusicEnabled = prefs[Keys.SLIDESHOW_MUSIC] ?: false,

            hiddenFolders = prefs[Keys.HIDDEN_FOLDERS] ?: emptySet(),
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: false,
            rescanOnStart = prefs[Keys.RESCAN_ON_START] ?: true,
            thumbnailQuality = thumbQuality,

            privatePinHash = prefs[Keys.PRIVATE_PIN_HASH],
            hidePrivateFromLibrary = prefs[Keys.HIDE_PRIVATE_FROM_LIBRARY] ?: true,
            flagSecurePrivate = prefs[Keys.FLAG_SECURE_PRIVATE] ?: true,

            screenshotFolder = sanitizeSubFolder(prefs[Keys.SCREENSHOT_FOLDER], "Pictures/vidPlay"),
            trimmedFolder = sanitizeSubFolder(prefs[Keys.TRIMMED_FOLDER], "Movies/vidPlay"),
            mp3Folder = sanitizeSubFolder(prefs[Keys.MP3_FOLDER], "Music/vidPlay")
        )
    }

    private fun sanitizeSubFolder(raw: String?, fallback: String): String {
        val clean = raw?.trim()?.trim('/')?.replace("..", "")
        return if (clean.isNullOrBlank()) fallback else clean
    }

    // Appearance setters
    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUseAdaptiveColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_ADAPTIVE_COLOR] = enabled }
    }

    suspend fun setViewMode(mode: ViewMode) {
        context.dataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun setSortOption(option: SortOption) {
        context.dataStore.edit { it[Keys.SORT_OPTION] = option.name }
    }

    // Player setters
    suspend fun setDefaultPlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.DEFAULT_PLAYBACK_SPEED] = speed.coerceIn(0.25f, 4.0f) }
    }

    suspend fun setResumePlayback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RESUME_PLAYBACK] = enabled }
    }

    suspend fun setHardwareDecoding(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HARDWARE_DECODING] = enabled }
    }

    suspend fun setDefaultAspectRatio(mode: AspectRatioMode) {
        context.dataStore.edit { it[Keys.DEFAULT_ASPECT_RATIO] = mode.name }
    }

    suspend fun setSwipeGesturesEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SWIPE_GESTURES] = enabled }
    }

    suspend fun setSwipeSensitivity(value: Float) {
        context.dataStore.edit { it[Keys.SWIPE_SENSITIVITY] = value.coerceIn(0.4f, 2.0f) }
    }

    suspend fun setDoubleTapSkipSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.DOUBLE_TAP_SKIP_SECONDS] = seconds.coerceIn(5, 60) }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setOrientationMode(mode: OrientationMode) {
        context.dataStore.edit { it[Keys.ORIENTATION_MODE] = mode.name }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    // Subtitle setters
    suspend fun setAutoLoadSrt(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_LOAD_SRT] = enabled }
    }

    suspend fun setSubtitleSize(preset: SubtitleSizePreset) {
        context.dataStore.edit { it[Keys.SUBTITLE_SIZE] = preset.ordinal }
    }

    suspend fun setSubtitleColor(color: SubtitleColorPreset) {
        context.dataStore.edit { it[Keys.SUBTITLE_COLOR] = color.name }
    }

    suspend fun setSubtitleBackground(bg: SubtitleBgPreset) {
        context.dataStore.edit { it[Keys.SUBTITLE_BACKGROUND] = bg.name }
    }

    suspend fun setDefaultSubtitleDelayMs(delayMs: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_SUBTITLE_DELAY_MS] = delayMs.coerceIn(-10_000, 10_000) }
    }

    // Audio setters
    suspend fun setDefaultAudioLanguage(languageCode: String) {
        context.dataStore.edit { it[Keys.DEFAULT_AUDIO_LANGUAGE] = languageCode.trim() }
    }

    suspend fun setVolumeBoostLimitPercent(limit: Int) {
        val clamped = limit.coerceIn(100, 200)
        context.dataStore.edit {
            it[Keys.VOLUME_BOOST_LIMIT] = clamped
            val cur = it[Keys.VOLUME_BOOST_PERCENT] ?: 100
            if (cur > clamped) {
                it[Keys.VOLUME_BOOST_PERCENT] = clamped
            }
        }
    }

    suspend fun setAudioOnlyDefault(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUDIO_ONLY_DEFAULT] = enabled }
    }

    suspend fun setBackgroundPlayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BACKGROUND_PLAY_ENABLED] = enabled }
    }

    suspend fun setEqualizerConfig(
        enabled: Boolean,
        presetIndex: Int,
        preAmp: Float,
        bands: List<Float>
    ) {
        context.dataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_PRESET_INDEX] = presetIndex
            it[Keys.EQ_PREAMP] = preAmp
            it[Keys.EQ_BANDS] = bands.joinToString(",")
        }
    }

    suspend fun setVolumeBoostPercent(percent: Int) {
        context.dataStore.edit {
            val limit = (it[Keys.VOLUME_BOOST_LIMIT] ?: 200).coerceIn(100, 200)
            it[Keys.VOLUME_BOOST_PERCENT] = percent.coerceIn(0, limit)
        }
    }

    suspend fun setNightMode(enabled: Boolean, warmth: Float) {
        context.dataStore.edit {
            it[Keys.NIGHT_MODE_ENABLED] = enabled
            it[Keys.NIGHT_MODE_WARMTH] = warmth.coerceIn(0.05f, 1f)
        }
    }

    // Popup & PiP setters
    suspend fun setPipEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PIP_ENABLED] = enabled }
    }

    suspend fun setPopupPlayerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.POPUP_PLAYER_ENABLED] = enabled }
    }

    suspend fun setPopupSize(size: PopupSizePreset) {
        context.dataStore.edit { it[Keys.POPUP_SIZE] = size.name }
    }

    // Slideshow setters
    suspend fun setSlideshowIntervalSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.SLIDESHOW_INTERVAL] = seconds.coerceIn(2, 30) }
    }

    suspend fun setSlideshowTransition(transition: SlideshowTransition) {
        context.dataStore.edit { it[Keys.SLIDESHOW_TRANSITION] = transition.name }
    }

    suspend fun setSlideshowShuffle(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SLIDESHOW_SHUFFLE] = enabled }
    }

    suspend fun setSlideshowRepeat(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SLIDESHOW_REPEAT] = enabled }
    }

    suspend fun setSlideshowMusicEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SLIDESHOW_MUSIC] = enabled }
    }

    // Library setters
    suspend fun setHiddenFolders(folders: Set<String>) {
        context.dataStore.edit { it[Keys.HIDDEN_FOLDERS] = folders }
    }

    suspend fun setShowHiddenFiles(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_HIDDEN_FILES] = enabled }
    }

    suspend fun setRescanOnStart(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RESCAN_ON_START] = enabled }
    }

    suspend fun setThumbnailQuality(quality: ThumbnailQuality) {
        context.dataStore.edit { it[Keys.THUMBNAIL_QUALITY] = quality.name }
    }

    // Privacy setters
    suspend fun setPrivatePinHash(saltedHash: String?) {
        context.dataStore.edit {
            if (saltedHash == null) {
                it.remove(Keys.PRIVATE_PIN_HASH)
            } else {
                it[Keys.PRIVATE_PIN_HASH] = saltedHash
            }
        }
    }

    suspend fun setHidePrivateFromLibrary(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_PRIVATE_FROM_LIBRARY] = enabled }
    }

    suspend fun setFlagSecurePrivate(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLAG_SECURE_PRIVATE] = enabled }
    }

    // Storage setters
    suspend fun setScreenshotFolder(folder: String) {
        context.dataStore.edit { it[Keys.SCREENSHOT_FOLDER] = sanitizeSubFolder(folder, "Pictures/vidPlay") }
    }

    suspend fun setTrimmedFolder(folder: String) {
        context.dataStore.edit { it[Keys.TRIMMED_FOLDER] = sanitizeSubFolder(folder, "Movies/vidPlay") }
    }

    suspend fun setMp3Folder(folder: String) {
        context.dataStore.edit { it[Keys.MP3_FOLDER] = sanitizeSubFolder(folder, "Music/vidPlay") }
    }
}
