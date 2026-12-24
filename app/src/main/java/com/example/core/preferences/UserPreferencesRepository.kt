package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AudioSortOrder
import com.example.domain.model.EqPreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sonoraDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "sonora_settings")

data class UserPreferences(
  val themeMode: ThemeMode = ThemeMode.DARK,
  val dynamicColor: Boolean = false,
  val sortOrder: AudioSortOrder = AudioSortOrder.TITLE_ASC,
  val eqPreset: EqPreset = EqPreset.NORMAL,
  val eqBandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
  val bassBoostStrength: Int = 0,
  val virtualizerStrength: Int = 0,
  val loudnessGainMb: Int = 0,
  val gaplessEnabled: Boolean = true,
  val crossfadeSeconds: Int = 0,
  val lyricsOverlayEnabled: Boolean = true,
  val visualizerOverlayEnabled: Boolean = true,
  val safFolderUris: Set<String> = emptySet(),
)

class UserPreferencesRepository(private val context: Context) {
  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val SORT_ORDER = stringPreferencesKey("sort_order")
    val EQ_PRESET = stringPreferencesKey("eq_preset")
    val EQ_BANDS = stringPreferencesKey("eq_bands_mb")
    val BASS_BOOST = intPreferencesKey("bass_boost_strength")
    val VIRTUALIZER = intPreferencesKey("virtualizer_strength")
    val LOUDNESS_GAIN = intPreferencesKey("loudness_gain_mb")
    val GAPLESS = booleanPreferencesKey("gapless_enabled")
    val CROSSFADE_SEC = intPreferencesKey("crossfade_seconds")
    val LYRICS_OVERLAY = booleanPreferencesKey("lyrics_overlay_enabled")
    val VISUALIZER_OVERLAY = booleanPreferencesKey("visualizer_overlay_enabled")
    val SAF_FOLDER_URIS = stringSetPreferencesKey("saf_folder_uris")
  }

  val preferencesFlow: Flow<UserPreferences> =
    context.sonoraDataStore.data.map { prefs ->
      val themeMode =
        prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
          ?: ThemeMode.DARK
      val sortOrder =
        prefs[Keys.SORT_ORDER]?.let { runCatching { AudioSortOrder.valueOf(it) }.getOrNull() }
          ?: AudioSortOrder.TITLE_ASC
      val eqPreset =
        prefs[Keys.EQ_PRESET]?.let { runCatching { EqPreset.valueOf(it) }.getOrNull() }
          ?: EqPreset.NORMAL
      val bandLevels =
        prefs[Keys.EQ_BANDS]
          ?.split(",")
          ?.mapNotNull { it.trim().toIntOrNull() }
          ?.takeIf { it.size == 5 } ?: eqPreset.bandLevelsMb

      UserPreferences(
        themeMode = themeMode,
        dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
        sortOrder = sortOrder,
        eqPreset = eqPreset,
        eqBandLevelsMb = bandLevels,
        bassBoostStrength = (prefs[Keys.BASS_BOOST] ?: 0).coerceIn(0, 1000),
        virtualizerStrength = (prefs[Keys.VIRTUALIZER] ?: 0).coerceIn(0, 1000),
        loudnessGainMb = (prefs[Keys.LOUDNESS_GAIN] ?: 0).coerceIn(0, 1000),
        gaplessEnabled = prefs[Keys.GAPLESS] ?: true,
        crossfadeSeconds = (prefs[Keys.CROSSFADE_SEC] ?: 0).coerceIn(0, 12),
        lyricsOverlayEnabled = prefs[Keys.LYRICS_OVERLAY] ?: true,
        visualizerOverlayEnabled = prefs[Keys.VISUALIZER_OVERLAY] ?: true,
        safFolderUris = prefs[Keys.SAF_FOLDER_URIS] ?: emptySet(),
      )
    }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.sonoraDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setDynamicColor(enabled: Boolean) {
    context.sonoraDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
  }

  suspend fun setSortOrder(order: AudioSortOrder) {
    context.sonoraDataStore.edit { it[Keys.SORT_ORDER] = order.name }
  }

  suspend fun setEqPreset(preset: EqPreset) {
    context.sonoraDataStore.edit { prefs ->
      prefs[Keys.EQ_PRESET] = preset.name
      if (preset != EqPreset.CUSTOM) {
        prefs[Keys.EQ_BANDS] = preset.bandLevelsMb.joinToString(",")
      }
    }
  }

  suspend fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
    if (bandIndex !in 0..4) return
    context.sonoraDataStore.edit { prefs ->
      val current =
        prefs[Keys.EQ_BANDS]
          ?.split(",")
          ?.mapNotNull { it.trim().toIntOrNull() }
          ?.takeIf { it.size == 5 }
          ?.toMutableList() ?: mutableListOf(0, 0, 0, 0, 0)
      current[bandIndex] = levelMb.coerceIn(-1500, 1500)
      prefs[Keys.EQ_PRESET] = EqPreset.CUSTOM.name
      prefs[Keys.EQ_BANDS] = current.joinToString(",")
    }
  }

  suspend fun resetEqualizer() {
    context.sonoraDataStore.edit { prefs ->
      prefs[Keys.EQ_PRESET] = EqPreset.NORMAL.name
      prefs[Keys.EQ_BANDS] = EqPreset.NORMAL.bandLevelsMb.joinToString(",")
      prefs[Keys.BASS_BOOST] = 0
      prefs[Keys.VIRTUALIZER] = 0
      prefs[Keys.LOUDNESS_GAIN] = 0
    }
  }

  suspend fun setBassBoost(strength: Int) {
    context.sonoraDataStore.edit { it[Keys.BASS_BOOST] = strength.coerceIn(0, 1000) }
  }

  suspend fun setVirtualizer(strength: Int) {
    context.sonoraDataStore.edit { it[Keys.VIRTUALIZER] = strength.coerceIn(0, 1000) }
  }

  suspend fun setLoudnessGain(gainMb: Int) {
    context.sonoraDataStore.edit { it[Keys.LOUDNESS_GAIN] = gainMb.coerceIn(0, 1000) }
  }

  suspend fun setGaplessEnabled(enabled: Boolean) {
    context.sonoraDataStore.edit { it[Keys.GAPLESS] = enabled }
  }

  suspend fun setCrossfadeSeconds(seconds: Int) {
    context.sonoraDataStore.edit { it[Keys.CROSSFADE_SEC] = seconds.coerceIn(0, 12) }
  }

  suspend fun setLyricsOverlayEnabled(enabled: Boolean) {
    context.sonoraDataStore.edit { it[Keys.LYRICS_OVERLAY] = enabled }
  }

  suspend fun setVisualizerOverlayEnabled(enabled: Boolean) {
    context.sonoraDataStore.edit { it[Keys.VISUALIZER_OVERLAY] = enabled }
  }

  suspend fun addSafFolderUri(uri: String) {
    context.sonoraDataStore.edit { prefs ->
      val updated = (prefs[Keys.SAF_FOLDER_URIS] ?: emptySet()).toMutableSet()
      updated.add(uri)
      prefs[Keys.SAF_FOLDER_URIS] = updated
    }
  }

  suspend fun removeSafFolderUri(uri: String) {
    context.sonoraDataStore.edit { prefs ->
      val updated = (prefs[Keys.SAF_FOLDER_URIS] ?: emptySet()).toMutableSet()
      updated.remove(uri)
      prefs[Keys.SAF_FOLDER_URIS] = updated
    }
  }
}
