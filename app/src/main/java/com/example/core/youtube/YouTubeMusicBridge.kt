package com.example.core.youtube

import android.webkit.JavascriptInterface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class YouTubePlaybackSnapshot(
  val title: String = "",
  val artist: String = "",
  val artworkUrl: String? = null,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val hasActiveMedia: Boolean = false,
)

/**
 * Lightweight JS bridge injected into YouTube Music WebView to expose real track metadata,
 * play/pause state, position/duration, and allow Now Playing / ROM notification transport controls
 * to control YouTube Music seamlessly.
 */
class YouTubeMusicBridge(
  private val onPlaybackUpdated: (YouTubePlaybackSnapshot) -> Unit,
) {
  private val _snapshot = MutableStateFlow(YouTubePlaybackSnapshot())
  val snapshot: StateFlow<YouTubePlaybackSnapshot> = _snapshot.asStateFlow()

  @JavascriptInterface
  fun onMediaUpdate(
    title: String?,
    artist: String?,
    artworkUrl: String?,
    isPlaying: Boolean,
    positionSec: Double,
    durationSec: Double,
  ) {
    val cleanTitle = title?.trim().orEmpty()
    val hasMedia = cleanTitle.isNotBlank() || durationSec > 0.0 || isPlaying
    if (!hasMedia) return
    val posMs = (positionSec.coerceAtLeast(0.0) * 1000.0).toLong()
    val durMs = (durationSec.coerceAtLeast(0.0) * 1000.0).toLong()
    val snap =
      YouTubePlaybackSnapshot(
        title = cleanTitle.ifBlank { "YouTube Music" },
        artist = artist?.trim().orEmpty().ifBlank { "YouTube Music" },
        artworkUrl = artworkUrl?.takeIf { it.startsWith("https://") },
        isPlaying = isPlaying,
        positionMs = posMs,
        durationMs = durMs,
        hasActiveMedia = true,
      )
    _snapshot.value = snap
    onPlaybackUpdated(snap)
  }

  companion object {
    const val JS_INTERFACE_NAME = "SonoraYtBridge"

    val INJECT_MEDIA_HOOK_JS: String =
      """
      (function() {
        if (window.__sonoraHookInstalled) return;
        window.__sonoraHookInstalled = true;

        function getMedia() {
          return document.querySelector('video') || document.querySelector('audio');
        }

        function emitState() {
          try {
            var m = getMedia();
            var md = (navigator.mediaSession && navigator.mediaSession.metadata) || null;
            var title = md && md.title ? md.title : '';
            var artist = md && md.artist ? md.artist : '';
            var art = '';
            if (md && md.artwork && md.artwork.length > 0) {
              art = md.artwork[md.artwork.length - 1].src || '';
            }
            if (!title) {
              var titleEl = document.querySelector('.title.ytmusic-player-bar');
              if (titleEl) title = titleEl.textContent || '';
            }
            if (!artist) {
              var subEl = document.querySelector('.byline.ytmusic-player-bar');
              if (subEl) artist = subEl.textContent || '';
            }
            var playing = m ? (!m.paused && !m.ended) : (navigator.mediaSession && navigator.mediaSession.playbackState === 'playing');
            var pos = (m && isFinite(m.currentTime)) ? m.currentTime : 0;
            var dur = (m && isFinite(m.duration)) ? m.duration : 0;
            if (title || playing || dur > 0) {
              window.SonoraYtBridge.onMediaUpdate(title, artist, art, !!playing, pos, dur);
            }
          } catch (e) {}
        }

        window.__sonoraPlay = function() {
          var m = getMedia();
          if (m && m.paused) { m.play().catch(function(){}); }
          else {
            var btn = document.querySelector('.play-pause-button');
            if (btn) btn.click();
          }
          setTimeout(emitState, 120);
        };
        window.__sonoraPause = function() {
          var m = getMedia();
          if (m && !m.paused) { m.pause(); }
          setTimeout(emitState, 120);
        };
        window.__sonoraToggle = function() {
          var m = getMedia();
          if (m) {
            if (m.paused) m.play().catch(function(){});
            else m.pause();
          } else {
            var btn = document.querySelector('.play-pause-button');
            if (btn) btn.click();
          }
          setTimeout(emitState, 120);
        };
        window.__sonoraNext = function() {
          var btn = document.querySelector('.next-button');
          if (btn) btn.click();
          setTimeout(emitState, 350);
        };
        window.__sonoraPrev = function() {
          var btn = document.querySelector('.previous-button');
          if (btn) btn.click();
          setTimeout(emitState, 350);
        };
        window.__sonoraSeek = function(sec) {
          var m = getMedia();
          if (m && isFinite(sec)) {
            m.currentTime = Math.max(0, sec);
            emitState();
          }
        };

        setInterval(emitState, 1000);
        document.addEventListener('play', emitState, true);
        document.addEventListener('pause', emitState, true);
        document.addEventListener('loadedmetadata', emitState, true);
      })();
      """.trimIndent()
  }
}
