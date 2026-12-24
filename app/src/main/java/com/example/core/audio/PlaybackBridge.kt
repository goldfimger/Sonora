package com.example.core.audio

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveMediaSnapshot(
  val title: String = "",
  val subtitle: String = "",
  val artworkUrl: String? = null,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val isYouTubeMusic: Boolean = false,
)

interface PlaybackTransportCallbacks {
  fun onPlay()
  fun onPause()
  fun onTogglePlayPause()
  fun onSkipNext()
  fun onSkipPrevious()
  fun onSeekTo(positionMs: Long)
  fun onStopFromNotification()
}

/**
 * Lightweight in-process bridge between SonoraViewModel (local + YT Music controller) and
 * SonoraPlaybackService (native ROM MediaSession & MediaStyle notification).
 */
object PlaybackBridge {
  @Volatile var callbacks: PlaybackTransportCallbacks? = null

  private val _mediaState = MutableStateFlow(ActiveMediaSnapshot())
  val mediaState: StateFlow<ActiveMediaSnapshot> = _mediaState.asStateFlow()

  private var serviceStarted = false

  fun updateMedia(context: Context, snapshot: ActiveMediaSnapshot) {
    _mediaState.value = snapshot
    if (snapshot.title.isBlank()) {
      if (serviceStarted) {
        stopService(context)
      }
      return
    }
    if (snapshot.isPlaying || serviceStarted) {
      startOrUpdateService(context, isPlaying = snapshot.isPlaying)
    }
  }

  fun startOrUpdateService(context: Context, isPlaying: Boolean) {
    val intent =
      Intent(context, SonoraPlaybackService::class.java).apply {
        action = SonoraPlaybackService.ACTION_SYNC
      }
    runCatching {
      if (isPlaying && !serviceStarted) {
        ContextCompat.startForegroundService(context, intent)
      } else {
        context.startService(intent)
      }
      serviceStarted = true
    }.onFailure {
      // Android 12+ may restrict starting foreground service while backgrounded; ignore safely.
      runCatching {
        context.startService(intent)
        serviceStarted = true
      }
    }
  }

  fun markServiceStopped() {
    serviceStarted = false
  }

  fun stopService(context: Context) {
    serviceStarted = false
    runCatching {
      context.stopService(Intent(context, SonoraPlaybackService::class.java))
    }
  }
}
