package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.audio.SonoraPlayerEngine
import com.example.core.compat.DeviceCompat
import com.example.core.lyrics.LrcAutoLoader
import com.example.core.preferences.UserPreferences
import com.example.core.preferences.UserPreferencesRepository
import com.example.core.storage.SafAudioScanner
import com.example.data.ai.AudioDiagnosticsRepository
import com.example.data.local.LibraryRepository
import com.example.data.local.PlaylistEntity
import com.example.data.local.SonoraDatabase
import com.example.data.youtube.YouTubeMusicHelper
import com.example.domain.model.AudioFolder
import com.example.domain.model.AudioSortOrder
import com.example.domain.model.AudioTrack
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.EqPreset
import com.example.domain.model.LrcLine
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "SonoraViewModel"
private const val AUDIO_LAB_TIMEOUT_MS = 120_000L

const val SLEEP_TIMER_MIN_MINUTES = 15
const val SLEEP_TIMER_MAX_MINUTES = 120

sealed interface AudioLabUiState {
  data object Idle : AudioLabUiState

  data class Thinking(val prompt: String) : AudioLabUiState

  data class Streaming(val prompt: String, val text: String) : AudioLabUiState

  data class Success(val prompt: String, val text: String) : AudioLabUiState

  data class Error(val prompt: String, val message: String) : AudioLabUiState
}

data class LyricsState(
  val sourceTitle: String? = null,
  val lines: List<LrcLine> = emptyList(),
  val activeLineIndex: Int = -1,
)

class SonoraViewModel(application: Application) : AndroidViewModel(application) {
  private val prefsRepo = UserPreferencesRepository(application)
  private val db = SonoraDatabase.getInstance(application)
  private val libraryRepo = LibraryRepository(db.musicLibraryDao())
  private val aiRepo = AudioDiagnosticsRepository()

  private val playerEngine =
    SonoraPlayerEngine(
      context = application,
      scope = viewModelScope,
      onTrackChanged = { track -> loadLyricsForSafUri(track?.lrcUri) },
      onPositionChanged = { posMs -> syncActiveLyricLine(posMs) },
    )

  val preferences: StateFlow<UserPreferences> =
    prefsRepo.preferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = UserPreferences(),
    )

  val playlists: StateFlow<List<PlaylistEntity>> =
    libraryRepo.playlists.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val favoritesCount: StateFlow<Int> =
    libraryRepo.favorites
      .map { it.size }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
      )

  val recentCount: StateFlow<Int> =
    libraryRepo.recentlyPlayed
      .map { it.size }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
      )

  val mostPlayedCount: StateFlow<Int> =
    libraryRepo.mostPlayed
      .map { it.size }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
      )

  val currentTrack: StateFlow<AudioTrack?> = playerEngine.currentTrack
  val playbackQueue: StateFlow<List<AudioTrack>> = playerEngine.queue
  val isPlaying: StateFlow<Boolean> = playerEngine.isPlaying
  val playbackPositionMs: StateFlow<Long> = playerEngine.positionMs
  val playbackDurationMs: StateFlow<Long> = playerEngine.durationMs
  val shuffleEnabled: StateFlow<Boolean> = playerEngine.shuffleEnabled
  val repeatAll: StateFlow<Boolean> = playerEngine.repeatAll

  private val _safFolders = MutableStateFlow<List<AudioFolder>>(emptyList())
  val safFolders: StateFlow<List<AudioFolder>> = _safFolders.asStateFlow()

  private val _allTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
  val allTracks: StateFlow<List<AudioTrack>> = _allTracks.asStateFlow()

  private val _isScanningSaf = MutableStateFlow(false)
  val isScanningSaf: StateFlow<Boolean> = _isScanningSaf.asStateFlow()

  private val _safMessage = MutableStateFlow<String?>(null)
  val safMessage: StateFlow<String?> = _safMessage.asStateFlow()

  private val _diagnostics = MutableStateFlow<DeviceDiagnostics?>(null)
  val diagnostics: StateFlow<DeviceDiagnostics?> = _diagnostics.asStateFlow()

  private val _hasAudioPermission = MutableStateFlow(DeviceCompat.hasAudioPermission(application))
  val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

  private val _hasNotificationPermission =
    MutableStateFlow(DeviceCompat.hasNotificationPermission(application))
  val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

  private val _pendingYouTubeUrl = MutableStateFlow<String?>(null)
  val pendingYouTubeUrl: StateFlow<String?> = _pendingYouTubeUrl.asStateFlow()

  private val _openYouTubeTabEvent = MutableStateFlow(false)
  val openYouTubeTabEvent: StateFlow<Boolean> = _openYouTubeTabEvent.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _lyricsState = MutableStateFlow(LyricsState())
  val lyricsState: StateFlow<LyricsState> = _lyricsState.asStateFlow()

  private val _sleepTimerRemainingSeconds = MutableStateFlow<Long?>(null)
  val sleepTimerRemainingSeconds: StateFlow<Long?> = _sleepTimerRemainingSeconds.asStateFlow()

  private val _sleepTimerFinishedMessage = MutableStateFlow<String?>(null)
  val sleepTimerFinishedMessage: StateFlow<String?> = _sleepTimerFinishedMessage.asStateFlow()

  private val _audioLabState = MutableStateFlow<AudioLabUiState>(AudioLabUiState.Idle)
  val audioLabState: StateFlow<AudioLabUiState> = _audioLabState.asStateFlow()

  private var activeAiJob: Job? = null
  private var sleepTimerJob: Job? = null
  private var safScanJob: Job? = null

  init {
    refreshDiagnostics()
    observeSavedSafFolders()
  }

  private fun observeSavedSafFolders() {
    viewModelScope.launch {
      prefsRepo.preferencesFlow
        .map { it.safFolderUris }
        .distinctUntilChanged()
        .collect { uris ->
          if (uris.isEmpty()) {
            _safFolders.value = emptyList()
            _allTracks.value = emptyList()
          } else {
            rescanSafFolders(uris)
          }
        }
    }
  }

  fun addSafFolder(treeUri: Uri) {
    val ctx = getApplication<Application>()
    runCatching {
      ctx.contentResolver.takePersistableUriPermission(
        treeUri,
        Intent.FLAG_GRANT_READ_URI_PERMISSION,
      )
    }
    viewModelScope.launch {
      prefsRepo.addSafFolderUri(treeUri.toString())
    }
  }

  fun removeSafFolder(treeUriString: String) {
    val ctx = getApplication<Application>()
    runCatching {
      ctx.contentResolver.releasePersistableUriPermission(
        Uri.parse(treeUriString),
        Intent.FLAG_GRANT_READ_URI_PERMISSION,
      )
    }
    viewModelScope.launch {
      prefsRepo.removeSafFolderUri(treeUriString)
    }
  }

  fun rescanSafFolders(uris: Set<String> = preferences.value.safFolderUris) {
    if (uris.isEmpty()) {
      _safFolders.value = emptyList()
      _allTracks.value = emptyList()
      _safMessage.value = null
      return
    }
    safScanJob?.cancel()
    safScanJob =
      viewModelScope.launch {
        _isScanningSaf.value = true
        _safMessage.value = null
        val result =
          withContext(Dispatchers.IO) {
            SafAudioScanner.scanTrees(getApplication(), uris)
          }
        _safFolders.value = result.folders
        _allTracks.value = result.tracks
        _isScanningSaf.value = false
        if (result.folders.isEmpty()) {
          _safMessage.value =
            if (result.skippedUris.isNotEmpty()) {
              "Izin folder kedaluwarsa. Pilih ulang folder musik."
            } else {
              "Tidak ditemukan file audio di folder yang dipilih."
            }
        }
      }
  }

  fun playTrack(track: AudioTrack, contextList: List<AudioTrack> = _allTracks.value) {
    playerEngine.playTrack(track, contextList)
  }

  fun togglePlayPause() = playerEngine.togglePlayPause()

  fun seekTo(positionMs: Long) = playerEngine.seekTo(positionMs)

  fun skipNext() = playerEngine.skipNext(autoAdvance = false)

  fun skipPrevious() = playerEngine.skipPrevious()

  fun toggleShuffle() = playerEngine.toggleShuffle()

  fun toggleRepeatAll() = playerEngine.toggleRepeatAll()

  fun refreshPermissions() {
    val ctx = getApplication<Application>()
    _hasAudioPermission.value = DeviceCompat.hasAudioPermission(ctx)
    _hasNotificationPermission.value = DeviceCompat.hasNotificationPermission(ctx)
  }

  fun refreshDiagnostics() {
    viewModelScope.launch {
      val result =
        withContext(Dispatchers.Default) { DeviceCompat.collectDiagnostics(getApplication()) }
      _diagnostics.value = result
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { prefsRepo.setThemeMode(mode) }
  }

  fun setDynamicColor(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setDynamicColor(enabled) }
  }

  fun setSortOrder(order: AudioSortOrder) {
    viewModelScope.launch { prefsRepo.setSortOrder(order) }
  }

  fun setEqPreset(preset: EqPreset) {
    viewModelScope.launch { prefsRepo.setEqPreset(preset) }
  }

  fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
    viewModelScope.launch { prefsRepo.setEqBandLevel(bandIndex, levelMb) }
  }

  fun resetEqualizer() {
    viewModelScope.launch { prefsRepo.resetEqualizer() }
  }

  fun setBassBoost(strength: Int) {
    viewModelScope.launch { prefsRepo.setBassBoost(strength) }
  }

  fun setVirtualizer(strength: Int) {
    viewModelScope.launch { prefsRepo.setVirtualizer(strength) }
  }

  fun setLoudnessGain(gainMb: Int) {
    viewModelScope.launch { prefsRepo.setLoudnessGain(gainMb) }
  }

  fun setGaplessEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setGaplessEnabled(enabled) }
  }

  fun setCrossfadeSeconds(seconds: Int) {
    viewModelScope.launch { prefsRepo.setCrossfadeSeconds(seconds) }
  }

  fun toggleLyricsOverlay() {
    val next = !preferences.value.lyricsOverlayEnabled
    viewModelScope.launch { prefsRepo.setLyricsOverlayEnabled(next) }
  }

  fun toggleVisualizerOverlay() {
    val next = !preferences.value.visualizerOverlayEnabled
    viewModelScope.launch { prefsRepo.setVisualizerOverlayEnabled(next) }
  }

  fun startSleepTimer(minutes: Int) {
    val clampedMinutes = minutes.coerceIn(SLEEP_TIMER_MIN_MINUTES, SLEEP_TIMER_MAX_MINUTES)
    sleepTimerJob?.cancel()
    _sleepTimerFinishedMessage.value = null
    val totalSeconds = clampedMinutes * 60L
    _sleepTimerRemainingSeconds.value = totalSeconds

    sleepTimerJob =
      viewModelScope.launch {
        var remaining = totalSeconds
        while (remaining > 0L) {
          delay(1_000L)
          remaining -= 1L
          _sleepTimerRemainingSeconds.value = remaining
        }
        _sleepTimerRemainingSeconds.value = null
        playerEngine.pause()
        _sleepTimerFinishedMessage.value = "Sleep timer selesai — pemutaran dihentikan."
      }
  }

  fun cancelSleepTimer() {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    _sleepTimerRemainingSeconds.value = null
  }

  fun consumeSleepTimerFinishedMessage() {
    _sleepTimerFinishedMessage.value = null
  }

  fun updatePlaybackPosition(positionMs: Long) {
    playerEngine.seekTo(positionMs)
  }

  private fun syncActiveLyricLine(positionMs: Long) {
    val lines = _lyricsState.value.lines
    if (lines.isNotEmpty()) {
      val activeIdx = lines.indexOfLast { it.timestampMs <= positionMs }
      if (activeIdx != _lyricsState.value.activeLineIndex) {
        _lyricsState.value = _lyricsState.value.copy(activeLineIndex = activeIdx)
      }
    }
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun createPlaylist(name: String, description: String = "") {
    viewModelScope.launch { libraryRepo.createPlaylist(name, description) }
  }

  fun deletePlaylist(playlistId: Long) {
    viewModelScope.launch { libraryRepo.deletePlaylist(playlistId) }
  }

  fun handleIncomingShareText(sharedText: String?) {
    if (sharedText.isNullOrBlank()) return
    val extracted = YouTubeMusicHelper.extractYouTubeUrl(sharedText) ?: return
    _pendingYouTubeUrl.value = extracted
    _openYouTubeTabEvent.value = true
  }

  fun consumePendingYouTubeUrl() {
    _pendingYouTubeUrl.value = null
  }

  fun consumeOpenYouTubeTabEvent() {
    _openYouTubeTabEvent.value = false
  }

  private fun loadLyricsForSafUri(lrcUriString: String?) {
    if (lrcUriString.isNullOrBlank()) {
      _lyricsState.value = LyricsState()
      return
    }
    viewModelScope.launch {
      val autoLoaded =
        withContext(Dispatchers.IO) {
          LrcAutoLoader.loadForContentUri(getApplication(), lrcUriString)
        }
      _lyricsState.value =
        if (autoLoaded != null) {
          val activeIdx =
            autoLoaded.lines.indexOfLast { it.timestampMs <= playbackPositionMs.value }
          LyricsState(
            sourceTitle = autoLoaded.fileName,
            lines = autoLoaded.lines,
            activeLineIndex = activeIdx,
          )
        } else {
          LyricsState()
        }
    }
  }

  /** Automatically resolves matching `<songName>.lrc` inside the track's directory. */
  fun loadLyricsForAudioPath(audioFilePath: String?) {
    viewModelScope.launch {
      val autoLoaded =
        withContext(Dispatchers.IO) { LrcAutoLoader.loadForAudioPath(audioFilePath) }
      _lyricsState.value =
        if (autoLoaded != null) {
          val activeIdx =
            autoLoaded.lines.indexOfLast { it.timestampMs <= playbackPositionMs.value }
          LyricsState(
            sourceTitle = autoLoaded.fileName,
            lines = autoLoaded.lines,
            activeLineIndex = activeIdx,
          )
        } else {
          LyricsState()
        }
    }
  }

  fun analyzeAudioQuery(userQuestion: String) {
    val cleanQuery = userQuestion.trim()
    if (cleanQuery.isEmpty()) return

    activeAiJob?.cancel()
    activeAiJob =
      viewModelScope.launch {
        _audioLabState.value = AudioLabUiState.Thinking(cleanQuery)
        val diag = _diagnostics.value
        val deviceContext =
          if (diag != null) {
            buildString {
              append("Device Context: ${diag.manufacturer} ${diag.model}, ")
              append("Android ${diag.androidRelease} (SDK ${diag.sdkInt}), ")
              append("ROM hint: ${diag.romFlavorHint}, ")
              append("RAM: ${"%.1f".format(diag.totalRamGb)} GB (lowRam=${diag.isLowRamDevice}), ")
              append(
                "Effects EQ=${diag.effectCapabilities.equalizerSupported}, " +
                  "BassBoost=${diag.effectCapabilities.bassBoostSupported}, " +
                  "Virtualizer=${diag.effectCapabilities.virtualizerSupported}, " +
                  "Loudness=${diag.effectCapabilities.loudnessEnhancerSupported}.\n\n"
              )
            }
          } else {
            ""
          }

        val fullPrompt = "$deviceContext User Question: $cleanQuery"

        try {
          val buffer = StringBuilder()
          withTimeout(AUDIO_LAB_TIMEOUT_MS) {
            aiRepo.analyzeStream(fullPrompt).collect { delta ->
              buffer.append(delta)
              _audioLabState.value = AudioLabUiState.Streaming(cleanQuery, buffer.toString())
            }
          }
          val finalText = buffer.toString()
          if (finalText.isNotBlank()) {
            _audioLabState.value = AudioLabUiState.Success(cleanQuery, finalText)
          } else {
            _audioLabState.value =
              AudioLabUiState.Error(cleanQuery, "Audio Lab returned an empty response.")
          }
        } catch (e: TimeoutCancellationException) {
          Log.e(TAG, "Audio Lab timed out", e)
          _audioLabState.value =
            AudioLabUiState.Error(
              cleanQuery,
              "Analysis timed out after 2 minutes. Try narrowing your question.",
            )
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.e(TAG, "Audio Lab AI request failed", e)
          _audioLabState.value =
            AudioLabUiState.Error(
              cleanQuery,
              e.localizedMessage ?: "Unable to reach Audio Lab diagnostics service.",
            )
        }
      }
  }

  fun clearAudioLab() {
    activeAiJob?.cancel()
    _audioLabState.value = AudioLabUiState.Idle
  }

  override fun onCleared() {
    super.onCleared()
    playerEngine.release()
  }
}
