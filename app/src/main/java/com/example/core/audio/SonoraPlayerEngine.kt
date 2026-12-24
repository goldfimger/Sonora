package com.example.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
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
 * 3 GB RAM / Exynos 850 devices. Plays SAF `content://` URIs directly with zero extra decoding
 * overhead and updates playback position only while actively playing.
 */
class SonoraPlayerEngine(
  private val context: Context,
  private val scope: CoroutineScope,
  private val onTrackChanged: (AudioTrack?) -> Unit,
  private val onPositionChanged: (Long) -> Unit,
) {
  private var mediaPlayer: MediaPlayer? = null
  private var positionJob: Job? = null
  private var prepared = false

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

  private var currentIndex: Int = -1

  fun playTrack(track: AudioTrack, trackList: List<AudioTrack>) {
    val effectiveQueue = if (trackList.isNotEmpty()) trackList else listOf(track)
    _queue.value = effectiveQueue
    currentIndex = effectiveQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
    startPlayback(effectiveQueue[currentIndex])
  }

  private fun startPlayback(track: AudioTrack) {
    stopPositionUpdates()
    releasePlayerOnly()
    prepared = false

    _currentTrack.value = track
    _positionMs.value = 0L
    _durationMs.value = track.durationMs
    onTrackChanged(track)
    onPositionChanged(0L)

    val uri = runCatching { Uri.parse(track.contentUri) }.getOrNull() ?: return

    val player =
      MediaPlayer().apply {
        setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        )
        setOnPreparedListener { mp ->
          prepared = true
          _durationMs.value = mp.duration.toLong().coerceAtLeast(0L)
          mp.start()
          _isPlaying.value = true
          startPositionUpdates()
        }
        setOnCompletionListener {
          _isPlaying.value = false
          stopPositionUpdates()
          skipNext(autoAdvance = true)
        }
        setOnErrorListener { _, what, extra ->
          Log.w(TAG, "MediaPlayer error what=$what extra=$extra for ${track.title}")
          _isPlaying.value = false
          prepared = false
          stopPositionUpdates()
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
    }
  }

  fun togglePlayPause() {
    val mp = mediaPlayer ?: run {
      val first = _queue.value.firstOrNull() ?: return
      currentIndex = 0
      startPlayback(first)
      return
    }
    if (!prepared) return

    if (mp.isPlaying) {
      mp.pause()
      _isPlaying.value = false
      stopPositionUpdates()
    } else {
      mp.start()
      _isPlaying.value = true
      startPositionUpdates()
    }
  }

  fun pause() {
    val mp = mediaPlayer ?: return
    if (prepared && mp.isPlaying) {
      mp.pause()
      _isPlaying.value = false
      stopPositionUpdates()
    }
  }

  fun seekTo(targetMs: Long) {
    val mp = mediaPlayer ?: return
    if (!prepared) return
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
    startPlayback(list[nextIdx])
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
    startPlayback(list[prevIdx])
  }

  fun toggleShuffle() {
    _shuffleEnabled.value = !_shuffleEnabled.value
  }

  fun toggleRepeatAll() {
    _repeatAll.value = !_repeatAll.value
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
    runCatching {
      mediaPlayer?.stop()
    }
    runCatching {
      mediaPlayer?.release()
    }
    mediaPlayer = null
    prepared = false
  }

  fun release() {
    stopPositionUpdates()
    releasePlayerOnly()
    _isPlaying.value = false
  }
}
