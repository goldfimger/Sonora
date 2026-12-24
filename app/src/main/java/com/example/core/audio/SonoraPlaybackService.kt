package com.example.core.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import com.example.MainActivity
import com.example.R
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Lightweight native Android MediaSession + MediaStyle foreground service. Uses the ROM's built-in
 * lockscreen/shade media player card (AOSP, One UI, LineageOS, Evolution X, crDroid) with zero
 * heavy media framework overhead.
 */
class SonoraPlaybackService : Service() {
  companion object {
    const val CHANNEL_ID = "sonora_media_playback"
    const val NOTIFICATION_ID = 1042

    const val ACTION_SYNC = "com.example.sonora.ACTION_SYNC"
    const val ACTION_PLAY_PAUSE = "com.example.sonora.ACTION_PLAY_PAUSE"
    const val ACTION_NEXT = "com.example.sonora.ACTION_NEXT"
    const val ACTION_PREVIOUS = "com.example.sonora.ACTION_PREVIOUS"
    const val ACTION_STOP = "com.example.sonora.ACTION_STOP"
  }

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private lateinit var mediaSession: MediaSession
  private lateinit var notificationManager: NotificationManager

  private var lastArtworkUrl: String? = null
  private var cachedArtworkBitmap: Bitmap? = null
  private var fallbackArtworkBitmap: Bitmap? = null
  private var isInForeground = false

  override fun onCreate() {
    super.onCreate()
    notificationManager = getSystemService(NotificationManager::class.java)
    createNotificationChannel()
    fallbackArtworkBitmap =
      runCatching { BitmapFactory.decodeResource(resources, R.drawable.img_album_placeholder) }
        .getOrNull()

    mediaSession =
      MediaSession(this, "SonoraMediaSession").apply {
        setCallback(
          object : MediaSession.Callback() {
            override fun onPlay() {
              PlaybackBridge.callbacks?.onPlay()
            }

            override fun onPause() {
              PlaybackBridge.callbacks?.onPause()
            }

            override fun onSkipToNext() {
              PlaybackBridge.callbacks?.onSkipNext()
            }

            override fun onSkipToPrevious() {
              PlaybackBridge.callbacks?.onSkipPrevious()
            }

            override fun onSeekTo(pos: Long) {
              PlaybackBridge.callbacks?.onSeekTo(pos)
            }

            override fun onStop() {
              PlaybackBridge.callbacks?.onStopFromNotification()
              dismissAndStop()
            }
          }
        )
        isActive = true
      }

    serviceScope.launch {
      PlaybackBridge.mediaState.collectLatest { snapshot ->
        if (snapshot.title.isBlank()) return@collectLatest
        if (snapshot.artworkUrl != lastArtworkUrl) {
          lastArtworkUrl = snapshot.artworkUrl
          cachedArtworkBitmap = null
          if (!snapshot.artworkUrl.isNullOrBlank()) {
            launch {
              val fetched = fetchArtworkBitmap(snapshot.artworkUrl)
              if (lastArtworkUrl == snapshot.artworkUrl && fetched != null) {
                cachedArtworkBitmap = fetched
                updateSessionAndNotification(PlaybackBridge.mediaState.value)
              }
            }
          }
        }
        updateSessionAndNotification(snapshot)
      }
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_PLAY_PAUSE -> PlaybackBridge.callbacks?.onTogglePlayPause()
      ACTION_NEXT -> PlaybackBridge.callbacks?.onSkipNext()
      ACTION_PREVIOUS -> PlaybackBridge.callbacks?.onSkipPrevious()
      ACTION_STOP -> {
        PlaybackBridge.callbacks?.onStopFromNotification()
        dismissAndStop()
        return START_NOT_STICKY
      }
    }

    val snapshot = PlaybackBridge.mediaState.value
    if (snapshot.title.isNotBlank()) {
      updateSessionAndNotification(snapshot)
    } else if (isInForeground) {
      dismissAndStop()
    }
    return START_NOT_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    PlaybackBridge.markServiceStopped()
    serviceScope.cancel()
    runCatching {
      mediaSession.isActive = false
      mediaSession.release()
    }
    super.onDestroy()
  }

  private fun updateSessionAndNotification(snapshot: ActiveMediaSnapshot) {
    val activeArt = cachedArtworkBitmap ?: fallbackArtworkBitmap

    val metadata =
      MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_TITLE, snapshot.title)
        .putString(
          MediaMetadata.METADATA_KEY_ARTIST,
          snapshot.subtitle.ifBlank { if (snapshot.isYouTubeMusic) "YouTube Music" else "Sonora" },
        )
        .putLong(MediaMetadata.METADATA_KEY_DURATION, snapshot.durationMs.coerceAtLeast(0L))
        .apply {
          if (activeArt != null) {
            putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, activeArt)
          }
        }
        .build()
    mediaSession.setMetadata(metadata)

    val actions =
      PlaybackState.ACTION_PLAY or
        PlaybackState.ACTION_PAUSE or
        PlaybackState.ACTION_PLAY_PAUSE or
        PlaybackState.ACTION_SKIP_TO_NEXT or
        PlaybackState.ACTION_SKIP_TO_PREVIOUS or
        PlaybackState.ACTION_SEEK_TO or
        PlaybackState.ACTION_STOP
    val stateCode =
      if (snapshot.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
    val playbackState =
      PlaybackState.Builder()
        .setActions(actions)
        .setState(stateCode, snapshot.positionMs.coerceAtLeast(0L), if (snapshot.isPlaying) 1f else 0f)
        .build()
    mediaSession.setPlaybackState(playbackState)

    val notification = buildNotification(snapshot, activeArt)
    if (snapshot.isPlaying) {
      if (!isInForeground) {
        runCatching {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
              NOTIFICATION_ID,
              notification,
              ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
          } else {
            startForeground(NOTIFICATION_ID, notification)
          }
          isInForeground = true
        }.onFailure {
          runCatching { notificationManager.notify(NOTIFICATION_ID, notification) }
        }
      } else {
        runCatching { notificationManager.notify(NOTIFICATION_ID, notification) }
      }
    } else {
      if (isInForeground) {
        stopForeground(STOP_FOREGROUND_DETACH)
        isInForeground = false
      }
      runCatching { notificationManager.notify(NOTIFICATION_ID, notification) }
    }
  }

  private fun buildNotification(
    snapshot: ActiveMediaSnapshot,
    artwork: Bitmap?,
  ): Notification {
    val openAppIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val contentPendingIntent =
      PendingIntent.getActivity(
        this,
        0,
        openAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val prevIntent = servicePendingIntent(1, ACTION_PREVIOUS)
    val playPauseIntent = servicePendingIntent(2, ACTION_PLAY_PAUSE)
    val nextIntent = servicePendingIntent(3, ACTION_NEXT)
    val deleteIntent = servicePendingIntent(4, ACTION_STOP)

    val playPauseIcon =
      if (snapshot.isPlaying) android.R.drawable.ic_media_pause
      else android.R.drawable.ic_media_play
    val playPauseLabel = if (snapshot.isPlaying) "Pause" else "Play"

    val mediaStyle =
      Notification.MediaStyle()
        .setMediaSession(mediaSession.sessionToken)
        .setShowActionsInCompactView(0, 1, 2)

    val builder =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Notification.Builder(this, CHANNEL_ID)
      } else {
        @Suppress("DEPRECATION")
        Notification.Builder(this)
      }

    return builder
      .setSmallIcon(R.drawable.ic_launcher_monochrome)
      .setContentTitle(snapshot.title)
      .setContentText(
        snapshot.subtitle.ifBlank { if (snapshot.isYouTubeMusic) "YouTube Music" else "Sonora" }
      )
      .setContentIntent(contentPendingIntent)
      .setDeleteIntent(deleteIntent)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
      .setCategory(Notification.CATEGORY_TRANSPORT)
      .setOnlyAlertOnce(true)
      .setOngoing(snapshot.isPlaying)
      .setShowWhen(false)
      .apply { if (artwork != null) setLargeIcon(artwork) }
      .addAction(
        Notification.Action.Builder(
          Icon.createWithResource(this, android.R.drawable.ic_media_previous),
          "Previous",
          prevIntent,
        ).build()
      )
      .addAction(
        Notification.Action.Builder(
          Icon.createWithResource(this, playPauseIcon),
          playPauseLabel,
          playPauseIntent,
        ).build()
      )
      .addAction(
        Notification.Action.Builder(
          Icon.createWithResource(this, android.R.drawable.ic_media_next),
          "Next",
          nextIntent,
        ).build()
      )
      .setStyle(mediaStyle)
      .build()
  }

  private fun servicePendingIntent(requestCode: Int, action: String): PendingIntent {
    val intent =
      Intent(this, SonoraPlaybackService::class.java).apply { this.action = action }
    return PendingIntent.getService(
      this,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          "Pemutaran Musik",
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = "Kontrol pemutaran musik di notifikasi dan layar kunci"
          setShowBadge(false)
          enableVibration(false)
          setSound(null, null)
          lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
      notificationManager.createNotificationChannel(channel)
    }
  }

  private fun dismissAndStop() {
    if (isInForeground) {
      stopForeground(STOP_FOREGROUND_REMOVE)
      isInForeground = false
    } else {
      notificationManager.cancel(NOTIFICATION_ID)
    }
    PlaybackBridge.markServiceStopped()
    stopSelf()
  }

  private suspend fun fetchArtworkBitmap(urlString: String): Bitmap? =
    withContext(Dispatchers.IO) {
      val normalized =
        when {
          urlString.startsWith("https://", ignoreCase = true) -> urlString
          urlString.startsWith("http://", ignoreCase = true) -> "https://" + urlString.substring(7)
          urlString.startsWith("//") -> "https:$urlString"
          else -> return@withContext null
        }
      runCatching {
        val connection =
          (URL(normalized).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 6_000
            instanceFollowRedirects = true
            setRequestProperty(
              "User-Agent",
              "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/130.0 Mobile Safari/537.36",
            )
            doInput = true
          }
        try {
          if (connection.responseCode !in 200..299) return@withContext null
          connection.inputStream.use { stream ->
            val raw = BitmapFactory.decodeStream(stream) ?: return@withContext null
            val maxDim = 256
            if (raw.width > maxDim || raw.height > maxDim) {
              val ratio = maxDim.toFloat() / maxOf(raw.width, raw.height)
              val scaled =
                Bitmap.createScaledBitmap(
                  raw,
                  (raw.width * ratio).toInt().coerceAtLeast(1),
                  (raw.height * ratio).toInt().coerceAtLeast(1),
                  true,
                )
              raw.recycle()
              scaled
            } else {
              raw
            }
          }
        } finally {
          connection.disconnect()
        }
      }.getOrNull()
    }
}
