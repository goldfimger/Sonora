package com.example.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.PowerManager
import android.util.Log
import com.example.domain.model.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "SonoraPlayerEngine"
private const val POSITION_POLL_MS = 500L

/**
 * Lightweight audio engine built on Android's native MediaPlayer for low memory footprint on
 * 3 GB RAM / Exynos 850 devices. Exposes audioSessionId for real FFT beat visualization and
 * supports queue reordering, appending, and paused state restoration across restarts.
 */
class SonoraPlayerEngine(
  private val context: Context,
  private val scope: CoroutineScope,
  private val onTrackChanged: (AudioTrack?) -> Unit,
  private val onPositionChanged: (Long) -> Unit,
  private val onPlaybackStateChanged: (Boolean) -> Unit = {},
  private val onQueueChanged: () -> Unit = {},
) {
  private var mediaPlayer: MediaPlayer? = null
  private var positionJob: Job? = null
  private var prepared = false
  private var pendingSeekMs: Long = 0L
  private var autoStartOnPrepare: Boolean = true

  private val _currentTrack = MutableStateFlow<AudioTrack?>(null)
  val currentTrack: StateFlow<AudioTrack?> = _currentTrack.asStateFlow()

  private val _queue = MutableStateFlow<List<AudioTrack>>(emptyList())
  val queue: StateFlow<List<AudioTrack>> = _queue.asStateFlow()

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val _positionMs = MutableStateFlow(0L)
  val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

  private val _durationMs = MutableStateFlow(0L)
  val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

  private val _shuffleEnabled = MutableStateFlow(false)
  val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

  private val _repeatAll = MutableStateFlow(false)
  val repeatAll: StateFlow<Boolean> = _repeatAll.asStateFlow()

  private val _audioSessionId = MutableStateFlow(0)
  val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

  private var currentIndex: Int = -1

  fun playTrack(track: AudioTrack, trackList: List<AudioTrack>) {
    val effectiveQueue = if (trackList.isNotEmpty()) trackList else listOf(track)
    _queue.value = effectiveQueue
    currentIndex = effectiveQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
    onQueueChanged()
    startPlayback(effectiveQueue[currentIndex], startImmediately = true, startPositionMs = 0L)
  }

  fun restoreState(
    track: AudioTrack,
    restoredQueue: List<AudioTrack>,
    positionMs: Long,
    shuffleEnabled: Boolean,
    repeatAll: Boolean,
  ) {
    val effectiveQueue = if (restoredQueue.isNotEmpty()) restoredQueue else listOf(track)
    _queue.value = effectiveQueue
    currentIndex = effectiveQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
    _shuffleEnabled.value = shuffleEnabled
    _repeatAll.value = repeatAll
    startPlayback(
      track = effectiveQueue[currentIndex],
      startImmediately = false,
      startPositionMs = positionMs.coerceAtLeast(0L),
    )
  }

  private fun startPlayback(
    track: AudioTrack,
    startImmediately: Boolean,
    startPositionMs: Long,
  ) {
    stopPositionUpdates()
    releasePlayerOnly()
    prepared = false
    autoStartOnPrepare = startImmediately
    pendingSeekMs = startPositionMs.coerceAtLeast(0L)

    _currentTrack.value = track
    _positionMs.value = pendingSeekMs
    _durationMs.value = track.durationMs
    _isPlaying.value = false
    onTrackChanged(track)
    onPositionChanged(pendingSeekMs)

    val uri = runCatching { Uri.parse(track.contentUri) }.getOrNull() ?: return

    val player =
      MediaPlayer().apply {
        setWakeMode(context.applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
        setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        )
        setOnPreparedListener { mp ->
          prepared = true
          val totalMs = mp.duration.toLong().coerceAtLeast(0L)
          _durationMs.value = totalMs
          _audioSessionId.value = runCatching { mp.audioSessionId }.getOrDefault(0)
          if (pendingSeekMs > 0L && totalMs > 0L) {
            val safeSeek = pendingSeekMs.coerceIn(0L, totalMs)
            runCatching { mp.seekTo(safeSeek.toInt()) }
            _positionMs.value = safeSeek
            onPositionChanged(safeSeek)
            pendingSeekMs = 0L
          }
          if (autoStartOnPrepare) {
            mp.start()
            _isPlaying.value = true
            onPlaybackStateChanged(true)
            startPositionUpdates()
          } else {
            _isPlaying.value = false
            onPlaybackStateChanged(false)
          }
        }
        setOnCompletionListener {
          _isPlaying.value = false
          stopPositionUpdates()
          onPlaybackStateChanged(false)
          skipNext(autoAdvance = true)
        }
        setOnErrorListener { _, what, extra ->
          Log.w(TAG, "MediaPlayer error what=$what extra=$extra for ${track.title}")
          _isPlaying.value = false
          prepared = false
          stopPositionUpdates()
          onPlaybackStateChanged(false)
          true
        }
      }

    mediaPlayer = player

    try {
      player.setDataSource(context, uri)
      player.prepareAsync()
    } catch (e: Exception) {
      Log.e(TAG, "Failed to play ${track.title}", e)
      _isPlaying.value = false
      releasePlayerOnly()
      onPlaybackStateChanged(false)
    }
  }

  fun play() {
    val mp = mediaPlayer ?: run {
      val target = _currentTrack.value ?: _queue.value.firstOrNull() ?: return
      if (currentIndex < 0) currentIndex = _queue.value.indexOfFirst { it.id == target.id }.coerceAtLeast(0)
      startPlayback(target, startImmediately = true, startPositionMs = _positionMs.value)
      return
    }
    if (!prepared) {
      autoStartOnPrepare = true
      return
    }
    if (!mp.isPlaying) {
      mp.start()
      _isPlaying.value = true
      onPlaybackStateChanged(true)
      startPositionUpdates()
    }
  }

  fun togglePlayPause() {
    val mp = mediaPlayer ?: run {
      val target = _currentTrack.value ?: _queue.value.firstOrNull() ?: return
      currentIndex = _queue.value.indexOfFirst { it.id == target.id }.coerceAtLeast(0)
      startPlayback(target, startImmediately = true, startPositionMs = _positionMs.value)
      return
    }
    if (!prepared) {
      autoStartOnPrepare = !autoStartOnPrepare
      return
    }

    if (mp.isPlaying) {
      mp.pause()
      _isPlaying.value = false
      stopPositionUpdates()
      onPlaybackStateChanged(false)
    } else {
      mp.start()
      _isPlaying.value = true
      onPlaybackStateChanged(true)
      startPositionUpdates()
    }
  }

  fun pause() {
    autoStartOnPrepare = false
    val mp = mediaPlayer ?: return
    if (prepared && mp.isPlaying) {
      mp.pause()
      _isPlaying.value = false
      stopPositionUpdates()
      onPlaybackStateChanged(false)
    }
  }

  fun seekTo(targetMs: Long) {
    val mp = mediaPlayer ?: return
    if (!prepared) {
      pendingSeekMs = targetMs.coerceAtLeast(0L)
      _positionMs.value = pendingSeekMs
      onPositionChanged(pendingSeekMs)
      return
    }
    val clamped = targetMs.coerceIn(0L, _durationMs.value.coerceAtLeast(0L))
    mp.seekTo(clamped.toInt())
    _positionMs.value = clamped
    onPositionChanged(clamped)
  }

  fun skipNext(autoAdvance: Boolean = false) {
    val list = _queue.value
    if (list.isEmpty()) return
    val nextIdx =
      when {
        _shuffleEnabled.value && list.size > 1 -> {
          val candidates = list.indices.filter { it != currentIndex }
          candidates.random()
        }
        currentIndex + 1 < list.size -> currentIndex + 1
        _repeatAll.value || !autoAdvance -> 0
        else -> {
          _positionMs.value = _durationMs.value
          onPositionChanged(_durationMs.value)
          return
        }
      }
    currentIndex = nextIdx
    startPlayback(list[nextIdx], startImmediately = true, startPositionMs = 0L)
  }

  fun skipPrevious() {
    val list = _queue.value
    if (list.isEmpty()) return
    if (_positionMs.value > 3_000L && prepared) {
      seekTo(0L)
      return
    }
    val prevIdx = if (currentIndex - 1 >= 0) currentIndex - 1 else list.lastIndex
    currentIndex = prevIdx
    startPlayback(list[prevIdx], startImmediately = true, startPositionMs = 0L)
  }

  fun addToQueue(track: AudioTrack): Boolean {
    val current = _queue.value.toMutableList()
    if (current.any { it.id == track.id }) return false
    current.add(track)
    _queue.value = current
    if (currentIndex < 0 && _currentTrack.value == null) {
      currentIndex = 0
      startPlayback(track, startImmediately = false, startPositionMs = 0L)
    }
    onQueueChanged()
    return true
  }

  fun moveQueueItem(fromIndex: Int, toIndex: Int) {
    val list = _queue.value.toMutableList()
    if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
    val item = list.removeAt(fromIndex)
    list.add(toIndex, item)
    val activeId = _currentTrack.value?.id
    _queue.value = list
    currentIndex = if (activeId != null) list.indexOfFirst { it.id == activeId } else -1
    onQueueChanged()
  }

  fun removeFromQueue(trackId: String) {
    val list = _queue.value.toMutableList()
    val idx = list.indexOfFirst { it.id == trackId }
    if (idx < 0) return
    val removingActive = _currentTrack.value?.id == trackId
    list.removeAt(idx)
    _queue.value = list
    if (list.isEmpty()) {
      currentIndex = -1
      stopPositionUpdates()
      releasePlayerOnly()
      _currentTrack.value = null
      _isPlaying.value = false
      _positionMs.value = 0L
      _durationMs.value = 0L
      onTrackChanged(null)
      onPlaybackStateChanged(false)
    } else if (removingActive) {
      val nextIdx = idx.coerceAtMost(list.lastIndex)
      currentIndex = nextIdx
      startPlayback(list[nextIdx], startImmediately = _isPlaying.value, startPositionMs = 0L)
    } else {
      val activeId = _currentTrack.value?.id
      currentIndex = if (activeId != null) list.indexOfFirst { it.id == activeId } else -1
    }
    onQueueChanged()
  }

  fun toggleShuffle() {
    _shuffleEnabled.value = !_shuffleEnabled.value
    onQueueChanged()
  }

  fun toggleRepeatAll() {
    _repeatAll.value = !_repeatAll.value
    onQueueChanged()
  }

  private fun startPositionUpdates() {
    stopPositionUpdates()
    positionJob =
      scope.launch {
        while (_isPlaying.value) {
          val mp = mediaPlayer
          if (mp != null && prepared) {
            val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(_positionMs.value)
            _positionMs.value = pos
            onPositionChanged(pos)
          }
          delay(POSITION_POLL_MS)
        }
      }
  }

  private fun stopPositionUpdates() {
    positionJob?.cancel()
    positionJob = null
  }

  private fun releasePlayerOnly() {
    _audioSessionId.value = 0
    runCatching { mediaPlayer?.stop() }
    runCatching { mediaPlayer?.release() }
    mediaPlayer = null
    prepared = false
  }

  fun release() {
    stopPositionUpdates()
    releasePlayerOnly()
    _isPlaying.value = false
  }
}
