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

private fun normalizeArtworkUrl(raw: String?): String? {
  val trimmed = raw?.trim().orEmpty()
  if (trimmed.isEmpty() || trimmed.startsWith("data:")) return null
  return when {
    trimmed.startsWith("https://", ignoreCase = true) -> trimmed
    trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
    trimmed.startsWith("//") -> "https:$trimmed"
    else -> null
  }
}

/**
 * Event-driven JS bridge for YouTube Music. Emits immediately on play/pause/metadata changes and
 * polls progress only while audio is actively playing, minimizing CPU/battery usage on low-RAM
 * devices. Extracts highest-resolution artwork from MediaSession, player bar DOM, or video ID.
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
    val normalizedArt = normalizeArtworkUrl(artworkUrl) ?: _snapshot.value.artworkUrl
    val snap =
      YouTubePlaybackSnapshot(
        title = cleanTitle.ifBlank { _snapshot.value.title.ifBlank { "YouTube Music" } },
        artist = artist?.trim().orEmpty().ifBlank { _snapshot.value.artist.ifBlank { "YouTube Music" } },
        artworkUrl = normalizedArt,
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

        var pollTimer = null;

        function getMedia() {
          return document.querySelector('video') || document.querySelector('audio');
        }

        function extractArtwork(md) {
          if (md && md.artwork && md.artwork.length > 0) {
            var best = '';
            var bestScore = -1;
            for (var i = 0; i < md.artwork.length; i++) {
              var a = md.artwork[i];
              if (!a || !a.src) continue;
              var sizes = (a.sizes || '').split('x');
              var score = parseInt(sizes[0], 10) || (i + 1) * 100;
              if (score >= bestScore) { bestScore = score; best = a.src; }
            }
            if (best) return best;
          }
          var barImg = document.querySelector('img.image.ytmusic-player-bar')
            || document.querySelector('#song-image img')
            || document.querySelector('ytmusic-player-bar img');
          if (barImg && barImg.currentSrc && barImg.currentSrc.indexOf('http') === 0) {
            return barImg.currentSrc;
          }
          if (barImg && barImg.src && barImg.src.indexOf('http') === 0) {
            return barImg.src;
          }
          try {
            var v = new URLSearchParams(location.search).get('v');
            if (v) return 'https://i.ytimg.com/vi/' + encodeURIComponent(v) + '/hqdefault.jpg';
          } catch (e) {}
          return '';
        }

        function emitState() {
          try {
            var m = getMedia();
            var md = (navigator.mediaSession && navigator.mediaSession.metadata) || null;
            var title = (md && md.title) ? md.title : '';
            var artist = (md && md.artist) ? md.artist : '';
            var art = extractArtwork(md);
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
            if (playing && !pollTimer) {
              pollTimer = setInterval(emitState, 1000);
            } else if (!playing && pollTimer) {
              clearInterval(pollTimer);
              pollTimer = null;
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
          setTimeout(emitState, 150);
        };
        window.__sonoraPause = function() {
          var m = getMedia();
          if (m && !m.paused) { m.pause(); }
          setTimeout(emitState, 150);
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
          setTimeout(emitState, 150);
        };
        window.__sonoraNext = function() {
          var btn = document.querySelector('.next-button');
          if (btn) btn.click();
          setTimeout(emitState, 400);
        };
        window.__sonoraPrev = function() {
          var btn = document.querySelector('.previous-button');
          if (btn) btn.click();
          setTimeout(emitState, 400);
        };
        window.__sonoraSeek = function(sec) {
          var m = getMedia();
          if (m && isFinite(sec)) {
            m.currentTime = Math.max(0, sec);
            emitState();
          }
        };

        document.addEventListener('play', emitState, true);
        document.addEventListener('pause', emitState, true);
        document.addEventListener('ended', emitState, true);
        document.addEventListener('loadedmetadata', emitState, true);
        document.addEventListener('seeked', emitState, true);
        document.addEventListener('yt-navigate-finish', function() { setTimeout(emitState, 300); }, true);
        emitState();
      })();
      """.trimIndent()
  }
}
