package com.python.vidplay.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.python.vidplay.data.model.SortOption
import com.python.vidplay.data.model.SubtitleSizePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "vidplay_prefs")

data class PlayerPreferences(
    val sortOption: SortOption = SortOption.DATE_DESC,
    val hardwareDecoding: Boolean = true,
    val subtitleSize: SubtitleSizePreset = SubtitleSizePreset.NORMAL,
    val autoPlayNext: Boolean = true,
    val eqEnabled: Boolean = false,
    val eqPresetIndex: Int = -1,
    val eqPreAmp: Float = 0f,
    val eqBands: List<Float> = emptyList(),
    val volumeBoostPercent: Int = 100,
    val nightModeEnabled: Boolean = false,
    val nightModeWarmth: Float = 0.45f,
    val privatePinHash: String? = null
)

class PlayerPreferencesRepository(private val context: Context) {

    private object Keys {
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val HARDWARE_DECODING = booleanPreferencesKey("hardware_decoding")
        val SUBTITLE_SIZE = intPreferencesKey("subtitle_size_ordinal")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_INDEX = intPreferencesKey("eq_preset_index")
        val EQ_PREAMP = floatPreferencesKey("eq_preamp")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val VOLUME_BOOST_PERCENT = intPreferencesKey("volume_boost_percent")
        val NIGHT_MODE_ENABLED = booleanPreferencesKey("night_mode_enabled")
        val NIGHT_MODE_WARMTH = floatPreferencesKey("night_mode_warmth")
        val PRIVATE_PIN_HASH = stringPreferencesKey("private_pin_hash")
    }

    val preferencesFlow: Flow<PlayerPreferences> = context.dataStore.data.map { prefs ->
        val sortName = prefs[Keys.SORT_OPTION] ?: SortOption.DATE_DESC.name
        val sortOption = SortOption.entries.firstOrNull { it.name == sortName } ?: SortOption.DATE_DESC
        val hwDecode = prefs[Keys.HARDWARE_DECODING] ?: true
        val subOrdinal = prefs[Keys.SUBTITLE_SIZE] ?: SubtitleSizePreset.NORMAL.ordinal
        val subSize = SubtitleSizePreset.entries.getOrElse(subOrdinal) { SubtitleSizePreset.NORMAL }
        val autoNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true
        val eqEnabled = prefs[Keys.EQ_ENABLED] ?: false
        val eqPreset = prefs[Keys.EQ_PRESET_INDEX] ?: -1
        val eqPreAmp = prefs[Keys.EQ_PREAMP] ?: 0f
        val eqBands = prefs[Keys.EQ_BANDS]
            ?.split(',')
            ?.mapNotNull { it.toFloatOrNull() }
            ?: emptyList()
        val volumeBoost = (prefs[Keys.VOLUME_BOOST_PERCENT] ?: 100).coerceIn(0, 200)
        val nightEnabled = prefs[Keys.NIGHT_MODE_ENABLED] ?: false
        val nightWarmth = (prefs[Keys.NIGHT_MODE_WARMTH] ?: 0.45f).coerceIn(0.05f, 1f)
        val pinHash = prefs[Keys.PRIVATE_PIN_HASH]

        PlayerPreferences(
            sortOption = sortOption,
            hardwareDecoding = hwDecode,
            subtitleSize = subSize,
            autoPlayNext = autoNext,
            eqEnabled = eqEnabled,
            eqPresetIndex = eqPreset,
            eqPreAmp = eqPreAmp,
            eqBands = eqBands,
            volumeBoostPercent = volumeBoost,
            nightModeEnabled = nightEnabled,
            nightModeWarmth = nightWarmth,
            privatePinHash = pinHash
        )
    }

    suspend fun setSortOption(option: SortOption) {
        context.dataStore.edit { it[Keys.SORT_OPTION] = option.name }
    }

    suspend fun setHardwareDecoding(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HARDWARE_DECODING] = enabled }
    }

    suspend fun setSubtitleSize(preset: SubtitleSizePreset) {
        context.dataStore.edit { it[Keys.SUBTITLE_SIZE] = preset.ordinal }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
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
        context.dataStore.edit { it[Keys.VOLUME_BOOST_PERCENT] = percent.coerceIn(0, 200) }
    }

    suspend fun setNightMode(enabled: Boolean, warmth: Float) {
        context.dataStore.edit {
            it[Keys.NIGHT_MODE_ENABLED] = enabled
            it[Keys.NIGHT_MODE_WARMTH] = warmth.coerceIn(0.05f, 1f)
        }
    }

    suspend fun setPrivatePinHash(saltedHash: String?) {
        context.dataStore.edit {
            if (saltedHash == null) {
                it.remove(Keys.PRIVATE_PIN_HASH)
            } else {
                it[Keys.PRIVATE_PIN_HASH] = saltedHash
            }
        }
    }
}
