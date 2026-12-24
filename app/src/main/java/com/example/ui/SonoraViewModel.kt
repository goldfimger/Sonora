package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.audio.ActiveMediaSnapshot
import com.example.core.audio.AudioVisualizerEngine
import com.example.core.audio.PlaybackBridge
import com.example.core.audio.PlaybackTransportCallbacks
import com.example.core.audio.SonoraPlayerEngine
import com.example.core.audio.TrackArtworkCache
import com.example.core.compat.DeviceCompat
import com.example.core.lyrics.LrcAutoLoader
import com.example.core.preferences.SavedPlaybackState
import com.example.core.preferences.UserPreferences
import com.example.core.preferences.UserPreferencesRepository
import com.example.core.storage.LocalAudioScanner
import com.example.core.youtube.YouTubePlaybackSnapshot
import com.example.data.ai.AudioDiagnosticsRepository
import com.example.data.local.LibraryRepository
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.SonoraDatabase
import com.example.data.youtube.YouTubeMusicHelper
import com.example.domain.model.AudioFolder
import com.example.domain.model.AudioSortOrder
import com.example.domain.model.AudioTrack
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.EqPreset
import com.example.domain.model.LrcLine
import com.example.ui.screens.YouTubeRemoteController
import com.example.ui.theme.ThemeMode
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "SonoraViewModel"
private const val AUDIO_LAB_TIMEOUT_MS = 120_000L
private const val POSITION_SAVE_INTERVAL_MS = 5_000L

const val SLEEP_TIMER_MIN_MINUTES = 15
const val SLEEP_TIMER_MAX_MINUTES = 120

enum class PlaybackSource {
  LOCAL,
  YOUTUBE_MUSIC,
}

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
  private val visualizerEngine = AudioVisualizerEngine(application)

  private var ytController: YouTubeRemoteController? = null
  private var lastPositionSavedAtMs = 0L
  private var playbackRestored = false

  private val _activeSource = MutableStateFlow(PlaybackSource.LOCAL)
  val activeSource: StateFlow<PlaybackSource> = _activeSource.asStateFlow()

  private val _ytSnapshot = MutableStateFlow(YouTubePlaybackSnapshot())
  val ytSnapshot: StateFlow<YouTubePlaybackSnapshot> = _ytSnapshot.asStateFlow()

  private val _currentTrack = MutableStateFlow<AudioTrack?>(null)
  val currentTrack: StateFlow<AudioTrack?> = _currentTrack.asStateFlow()

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val _playbackPositionMs = MutableStateFlow(0L)
  val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

  private val _playbackDurationMs = MutableStateFlow(0L)
  val playbackDurationMs: StateFlow<Long> = _playbackDurationMs.asStateFlow()

  private val _activeArtworkUrl = MutableStateFlow<String?>(null)
  val activeArtworkUrl: StateFlow<String?> = _activeArtworkUrl.asStateFlow()

  private val _actionMessage = MutableStateFlow<String?>(null)
  val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

  private val playerEngine =
    SonoraPlayerEngine(
      context = application,
      scope = viewModelScope,
      onTrackChanged = { track ->
        if (_activeSource.value == PlaybackSource.LOCAL) {
          _currentTrack.value = track
          _activeArtworkUrl.value = null
          _playbackDurationMs.value = track?.durationMs ?: 0L
          loadLyricsForSafUri(track?.lrcUri)
          syncMediaNotification()
          persistPlaybackState()
        }
      },
      onPositionChanged = { posMs ->
        if (_activeSource.value == PlaybackSource.LOCAL) {
          _playbackPositionMs.value = posMs
          syncActiveLyricLine(posMs)
          val now = System.currentTimeMillis()
          if (now - lastPositionSavedAtMs >= POSITION_SAVE_INTERVAL_MS) {
            lastPositionSavedAtMs = now
            persistPlaybackState()
            syncMediaNotification()
          }
        }
      },
      onPlaybackStateChanged = { playing ->
        if (_activeSource.value == PlaybackSource.LOCAL) {
          _isPlaying.value = playing
          _playbackDurationMs.value = _localDurationMs()
          syncMediaNotification()
          syncVisualizerState()
          if (!playing) persistPlaybackState()
        }
      },
      onQueueChanged = {
        persistPlaybackState()
      },
    )

  private fun _localDurationMs(): Long = playerEngine.durationMs.value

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

  val allPlaylistTracks: StateFlow<List<PlaylistTrackEntity>> =
    libraryRepo.allPlaylistTracks.stateIn(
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

  val playbackQueue: StateFlow<List<AudioTrack>> = playerEngine.queue
  val shuffleEnabled: StateFlow<Boolean> = playerEngine.shuffleEnabled
  val repeatAll: StateFlow<Boolean> = playerEngine.repeatAll
  val visualizerBars: StateFlow<FloatArray> = visualizerEngine.barLevels
  val hasRealVisualizerFft: StateFlow<Boolean> = visualizerEngine.hasRealFft

  private val _audioFolders = MutableStateFlow<List<AudioFolder>>(emptyList())
  val audioFolders: StateFlow<List<AudioFolder>> = _audioFolders.asStateFlow()

  private val _allTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
  val allTracks: StateFlow<List<AudioTrack>> = _allTracks.asStateFlow()

  private val _isScanningLibrary = MutableStateFlow(false)
  val isScanningLibrary: StateFlow<Boolean> = _isScanningLibrary.asStateFlow()

  private val _scanMessage = MutableStateFlow<String?>(null)
  val scanMessage: StateFlow<String?> = _scanMessage.asStateFlow()

  private val _diagnostics = MutableStateFlow<DeviceDiagnostics?>(null)
  val diagnostics: StateFlow<DeviceDiagnostics?> = _diagnostics.asStateFlow()

  private val _hasAudioPermission = MutableStateFlow(DeviceCompat.hasAudioPermission(application))
  val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

  private val _hasAllFilesAccess = MutableStateFlow(DeviceCompat.hasAllFilesAccess(application))
  val hasAllFilesAccess: StateFlow<Boolean> = _hasAllFilesAccess.asStateFlow()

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

  private var visualizerDesired = false
  private var activeAiJob: Job? = null
  private var sleepTimerJob: Job? = null
  private var scanJob: Job? = null

  init {
    PlaybackBridge.callbacks =
      object : PlaybackTransportCallbacks {
        override fun onPlay() {
          if (_activeSource.value == PlaybackSource.YOUTUBE_MUSIC) ytController?.play()
          else playerEngine.play()
        }

        override fun onPause() {
          if (_activeSource.value == PlaybackSource.YOUTUBE_MUSIC) ytController?.pause()
          else playerEngine.pause()
        }

        override fun onTogglePlayPause() = togglePlayPause()
        override fun onSkipNext() = skipNext()
        override fun onSkipPrevious() = skipPrevious()
        override fun onSeekTo(positionMs: Long) = seekTo(positionMs)

        override fun onStopFromNotification() {
          if (_activeSource.value == PlaybackSource.YOUTUBE_MUSIC) ytController?.pause()
          else playerEngine.pause()
          _isPlaying.value = false
          syncVisualizerState()
          persistPlaybackState()
        }
      }

    viewModelScope.launch {
      playerEngine.durationMs.collect { dur ->
        if (_activeSource.value == PlaybackSource.LOCAL && dur > 0L) {
          _playbackDurationMs.value = dur
        }
      }
    }

    refreshDiagnostics()
    if (_hasAllFilesAccess.value) {
      rescanLocalLibrary()
    }
  }

  fun setVisualizerActive(active: Boolean) {
    visualizerDesired = active
    syncVisualizerState()
  }

  private fun syncVisualizerState() {
    val shouldCapture = visualizerDesired && _isPlaying.value
    val sessionId =
      if (_activeSource.value == PlaybackSource.LOCAL) playerEngine.audioSessionId.value else 0
    visualizerEngine.attach(sessionId, active = shouldCapture)
  }

  fun registerYouTubeController(controller: YouTubeRemoteController?) {
    ytController = controller
  }

  fun onYouTubeMediaUpdate(snapshot: YouTubePlaybackSnapshot) {
    _ytSnapshot.value = snapshot
    val shouldActivate = snapshot.isPlaying || (_activeSource.value == PlaybackSource.YOUTUBE_MUSIC && snapshot.hasActiveMedia)
    if (!shouldActivate) return

    if (snapshot.isPlaying && _activeSource.value == PlaybackSource.LOCAL) {
      playerEngine.pause()
      _activeSource.value = PlaybackSource.YOUTUBE_MUSIC
      _lyricsState.value = LyricsState()
    }

    if (_activeSource.value == PlaybackSource.YOUTUBE_MUSIC) {
      _currentTrack.value =
        AudioTrack(
          id = "ytm:${snapshot.title}:${snapshot.artist}",
          title = snapshot.title.ifBlank { "YouTube Music" },
          artist = snapshot.artist.ifBlank { "YouTube Music" },
          album = "YouTube Music",
          durationMs = snapshot.durationMs,
          sizeBytes = 0L,
          folderId = "ytm",
          folderName = snapshot.artist.ifBlank { "YouTube Music" },
          extension = "YT MUSIC",
          mimeType = "audio/stream",
          contentUri = "",
          lrcUri = null,
        )
      _activeArtworkUrl.value = snapshot.artworkUrl ?: _activeArtworkUrl.value
      _isPlaying.value = snapshot.isPlaying
      _playbackPositionMs.value = snapshot.positionMs
      _playbackDurationMs.value = snapshot.durationMs
      syncVisualizerState()
      syncMediaNotification()
    }
  }

  private fun syncMediaNotification() {
    val track = _currentTrack.value
    if (track == null) {
      PlaybackBridge.updateMedia(getApplication(), ActiveMediaSnapshot())
      return
    }
    val isYt = _activeSource.value == PlaybackSource.YOUTUBE_MUSIC
    PlaybackBridge.updateMedia(
      getApplication(),
      ActiveMediaSnapshot(
        title = track.title,
        subtitle =
          if (isYt) "${track.artist} · YouTube Music"
          else "${track.folderName} · ${track.extension}",
        artworkUrl = _activeArtworkUrl.value,
        isPlaying = _isPlaying.value,
        positionMs = _playbackPositionMs.value,
        durationMs = _playbackDurationMs.value,
        isYouTubeMusic = isYt,
      ),
    )
  }

  fun rescanLocalLibrary() {
    val ctx = getApplication<Application>()
    if (!DeviceCompat.hasAllFilesAccess(ctx)) {
      _hasAllFilesAccess.value = false
      _audioFolders.value = emptyList()
      _allTracks.value = emptyList()
      _scanMessage.value = null
      return
    }
    scanJob?.cancel()
    scanJob =
      viewModelScope.launch {
        _isScanningLibrary.value = true
        _scanMessage.value = null
        val result = withContext(Dispatchers.IO) { LocalAudioScanner.scanAllStorage(ctx) }
        _audioFolders.value = result.folders
        _allTracks.value = result.tracks
        _isScanningLibrary.value = false
        if (result.folders.isEmpty()) {
          _scanMessage.value = "Tidak ditemukan file audio di penyimpanan internal atau kartu SD."
        } else if (!playbackRestored && _currentTrack.value == null) {
          restorePreviousPlayback(result.tracks)
        }
      }
  }

  private suspend fun restorePreviousPlayback(availableTracks: List<AudioTrack>) {
    playbackRestored = true
    val saved = runCatching { prefsRepo.loadPlaybackState() }.getOrNull() ?: return
    val lastId = saved.lastTrackId ?: return
    val byId = availableTracks.associateBy { it.id }
    val restoredQueue = saved.queueTrackIds.mapNotNull { byId[it] }
    val targetTrack = byId[lastId] ?: restoredQueue.firstOrNull() ?: return

    _activeSource.value = PlaybackSource.LOCAL
    playerEngine.restoreState(
      track = targetTrack,
      restoredQueue = if (restoredQueue.isNotEmpty()) restoredQueue else availableTracks,
      positionMs = saved.lastPositionMs,
      shuffleEnabled = saved.shuffleEnabled,
      repeatAll = saved.repeatAll,
    )
  }

  fun persistPlaybackState() {
    val localTrack = playerEngine.currentTrack.value
    val queueIds = playerEngine.queue.value.map { it.id }
    val pos = playerEngine.positionMs.value
    val shuffle = playerEngine.shuffleEnabled.value
    val repeat = playerEngine.repeatAll.value
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        prefsRepo.savePlaybackState(
          SavedPlaybackState(
            lastTrackId = localTrack?.id,
            queueTrackIds = queueIds,
            lastPositionMs = pos,
            shuffleEnabled = shuffle,
            repeatAll = repeat,
          )
        )
      }
    }
  }

  fun playTrack(track: AudioTrack, contextList: List<AudioTrack> = _allTracks.value) {
    if (_activeSource.value == PlaybackSource.YOUTUBE_MUSIC) {
      ytController?.pause()
    }
    _activeSource.value = PlaybackSource.LOCAL
    _activeArtworkUrl.value = null
    playerEngine.playTrack(track, contextList)
  }

  fun togglePlayPause() {
    if (_activeSource.value == PlaybackSource.YOUTUBE_MUSIC) {
      ytController?.togglePlayPause()
    } else {
      playerEngine.togglePlayPause()
    }
  }

  fun seekTo(positionMs: Long) {
    if (_activeSource.value == PlaybackSource.YOUTUBE_MUSIC) {
      ytController?.seekTo(positionMs)
      _playbackPositionMs.value = positionMs
    } else {
      playerEngine.seekTo(positionMs)
    }
  }

  fun skipNext() {
    if (_activeSource.value == PlaybackSource.YOUTUBE_MUSIC) {
      ytController?.next()
    } else {
      playerEngine.skipNext(autoAdvance = false)
    }
  }

  fun skipPrevious() {
    if (_activeSource.value == PlaybackSource.YOUTUBE_MUSIC) {
      ytController?.previous()
    } else {
      playerEngine.skipPrevious()
    }
  }

  fun toggleShuffle() = playerEngine.toggleShuffle()

  fun toggleRepeatAll() = playerEngine.toggleRepeatAll()

  fun addTrackToQueue(track: AudioTrack) {
    val added = playerEngine.addToQueue(track)
    _actionMessage.value =
      if (added) "\"${track.title}\" ditambahkan ke antrean."
      else "\"${track.title}\" sudah ada di antrean."
  }

  fun moveQueueItem(fromIndex: Int, toIndex: Int) {
    playerEngine.moveQueueItem(fromIndex, toIndex)
  }

  fun removeFromQueue(trackId: String) {
    playerEngine.removeFromQueue(trackId)
  }

  fun addTrackToPlaylist(playlist: PlaylistEntity, track: AudioTrack) {
    viewModelScope.launch {
      val inserted = libraryRepo.addTrackToPlaylist(playlist.id, track)
      _actionMessage.value =
        if (inserted) "Ditambahkan ke playlist \"${playlist.name}\"."
        else "Lagu sudah ada di \"${playlist.name}\"."
    }
  }

  fun createPlaylistAndAddTrack(name: String, track: AudioTrack) {
    viewModelScope.launch {
      val playlistId = libraryRepo.createPlaylist(name)
      if (playlistId > 0L) {
        libraryRepo.addTrackToPlaylist(playlistId, track)
        _actionMessage.value = "Ditambahkan ke playlist baru \"$name\"."
      }
    }
  }

  fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
    viewModelScope.launch {
      libraryRepo.removeTrackFromPlaylist(playlistId, trackId)
    }
  }

  fun deleteTrackFile(track: AudioTrack) {
    viewModelScope.launch {
      val deleted =
        withContext(Dispatchers.IO) {
          runCatching {
            val file = File(track.id)
            if (file.exists()) file.delete() else false
          }.getOrDefault(false)
        }
      if (deleted) {
        TrackArtworkCache.removeEntry(track.id)
        playerEngine.removeFromQueue(track.id)
        libraryRepo.removeTrackFromAllPlaylists(track.id)
        _allTracks.value = _allTracks.value.filterNot { it.id == track.id }
        _audioFolders.value =
          _audioFolders.value
            .map { folder -> folder.copy(tracks = folder.tracks.filterNot { it.id == track.id }) }
            .filter { it.tracks.isNotEmpty() }
        _actionMessage.value = "\"${track.title}\" dihapus."
      } else {
        _actionMessage.value = "Gagal menghapus \"${track.title}\"."
      }
    }
  }

  fun consumeActionMessage() {
    _actionMessage.value = null
  }

  fun refreshPermissions() {
    val ctx = getApplication<Application>()
    val hadAllFiles = _hasAllFilesAccess.value
    val nowHasAllFiles = DeviceCompat.hasAllFilesAccess(ctx)
    _hasAudioPermission.value = DeviceCompat.hasAudioPermission(ctx)
    _hasAllFilesAccess.value = nowHasAllFiles
    _hasNotificationPermission.value = DeviceCompat.hasNotificationPermission(ctx)

    if (nowHasAllFiles && (!hadAllFiles || _allTracks.value.isEmpty()) && !_isScanningLibrary.value) {
      rescanLocalLibrary()
    }
    syncVisualizerState()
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
    syncVisualizerState()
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
        if (_activeSource.value == PlaybackSource.YOUTUBE_MUSIC) ytController?.pause()
        else playerEngine.pause()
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
            autoLoaded.lines.indexOfLast { it.timestampMs <= _playbackPositionMs.value }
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
    persistPlaybackState()
    visualizerEngine.detach()
    PlaybackBridge.callbacks = null
    playerEngine.release()
    super.onCleared()
  }
}
