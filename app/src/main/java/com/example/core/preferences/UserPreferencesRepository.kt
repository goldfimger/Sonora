package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AudioSortOrder
import com.example.domain.model.EqPreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.sonoraDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "sonora_settings")

data class SavedPlaybackState(
  val lastTrackId: String? = null,
  val queueTrackIds: List<String> = emptyList(),
  val lastPositionMs: Long = 0L,
  val shuffleEnabled: Boolean = false,
  val repeatAll: Boolean = false,
)

data class UserPreferences(
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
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
    val LAST_TRACK_ID = stringPreferencesKey("last_track_id")
    val LAST_QUEUE_IDS = stringPreferencesKey("last_queue_ids_json")
    val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
    val LAST_SHUFFLE = booleanPreferencesKey("last_shuffle_enabled")
    val LAST_REPEAT_ALL = booleanPreferencesKey("last_repeat_all")
  }

  val preferencesFlow: Flow<UserPreferences> =
    context.sonoraDataStore.data.map { prefs ->
      val themeMode =
        prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
          ?: ThemeMode.SYSTEM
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
      )
    }

  suspend fun loadPlaybackState(): SavedPlaybackState {
    val prefs = context.sonoraDataStore.data.first()
    val rawQueue = prefs[Keys.LAST_QUEUE_IDS]
    val queueIds =
      if (!rawQueue.isNullOrBlank()) {
        runCatching {
          val arr = JSONArray(rawQueue)
          buildList(arr.length()) {
            for (i in 0 until arr.length()) {
              val id = arr.optString(i)
              if (id.isNotBlank()) add(id)
            }
          }
        }.getOrDefault(emptyList())
      } else {
        emptyList()
      }
    return SavedPlaybackState(
      lastTrackId = prefs[Keys.LAST_TRACK_ID]?.takeIf { it.isNotBlank() },
      queueTrackIds = queueIds,
      lastPositionMs = (prefs[Keys.LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L),
      shuffleEnabled = prefs[Keys.LAST_SHUFFLE] ?: false,
      repeatAll = prefs[Keys.LAST_REPEAT_ALL] ?: false,
    )
  }

  suspend fun savePlaybackState(state: SavedPlaybackState) {
    context.sonoraDataStore.edit { prefs ->
      if (state.lastTrackId.isNullOrBlank()) {
        prefs.remove(Keys.LAST_TRACK_ID)
      } else {
        prefs[Keys.LAST_TRACK_ID] = state.lastTrackId
      }
      val arr = JSONArray()
      state.queueTrackIds.forEach { arr.put(it) }
      prefs[Keys.LAST_QUEUE_IDS] = arr.toString()
      prefs[Keys.LAST_POSITION_MS] = state.lastPositionMs.coerceAtLeast(0L)
      prefs[Keys.LAST_SHUFFLE] = state.shuffleEnabled
      prefs[Keys.LAST_REPEAT_ALL] = state.repeatAll
    }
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
}
