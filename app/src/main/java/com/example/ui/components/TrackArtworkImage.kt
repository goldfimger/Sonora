package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.audio.TrackArtworkCache
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight artwork thumbnail backed by TrackArtworkCache (3 MB RGB_565 LRU cache). Renders
 * embedded album art in file lists & queue rows without external image libraries.
 */
@Composable
fun TrackArtworkThumbnail(
  trackId: String,
  isActive: Boolean,
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(12.dp),
) {
  var bitmap by remember(trackId) { mutableStateOf<Bitmap?>(TrackArtworkCache.getCachedThumbnail(trackId)) }

  LaunchedEffect(trackId) {
    if (bitmap == null && !trackId.startsWith("ytm:") && !TrackArtworkCache.hasNoArtwork(trackId)) {
      bitmap = TrackArtworkCache.loadThumbnail(trackId)
    }
  }

  val bgColor =
    if (isActive) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceContainerHigh

  Box(
    modifier = modifier.clip(shape).background(bgColor),
    contentAlignment = Alignment.Center,
  ) {
    val bmp = bitmap
    if (bmp != null && !bmp.isRecycled) {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      if (isActive) {
        Box(
          modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.GraphicEq,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(22.dp),
          )
        }
      }
    } else {
      Icon(
        imageVector = if (isActive) Icons.Outlined.GraphicEq else Icons.Outlined.MusicNote,
        contentDescription = null,
        tint =
          if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(24.dp),
      )
    }
  }
}

/**
 * Larger artwork image for Now Playing stage supporting both embedded local audio artwork and
 * remote YouTube Music HTTPS artwork URLs.
 */
@Composable
fun TrackStageArtwork(
  trackId: String?,
  artworkUrl: String?,
  contentDescription: String,
  modifier: Modifier = Modifier,
) {
  var bitmap by remember(trackId, artworkUrl) { mutableStateOf<Bitmap?>(null) }

  LaunchedEffect(trackId, artworkUrl) {
    bitmap =
      when {
        !artworkUrl.isNullOrBlank() -> {
          val normalized =
            when {
              artworkUrl.startsWith("https://", ignoreCase = true) -> artworkUrl
              artworkUrl.startsWith("http://", ignoreCase = true) -> "https://" + artworkUrl.substring(7)
              artworkUrl.startsWith("//") -> "https:$artworkUrl"
              else -> null
            }
          if (normalized != null) {
            withContext(Dispatchers.IO) {
              runCatching {
                val conn =
                  (URL(normalized).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 7_000
                    readTimeout = 7_000
                    instanceFollowRedirects = true
                    setRequestProperty(
                      "User-Agent",
                      "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/130.0 Mobile Safari/537.36",
                    )
                    doInput = true
                  }
                try {
                  if (conn.responseCode in 200..299) {
                    val bytes = conn.inputStream.use { it.readBytes() }
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    val maxDim = 512
                    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                      sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                  } else null
                } finally {
                  conn.disconnect()
                }
              }.getOrNull()
            }
          } else null
        }
        !trackId.isNullOrBlank() && !trackId.startsWith("ytm:") -> {
          TrackArtworkCache.loadLargeArtwork(trackId, maxSizePx = 512)
        }
        else -> null
      }
  }

  val bmp = bitmap
  if (bmp != null && !bmp.isRecycled) {
    Image(
      bitmap = bmp.asImageBitmap(),
      contentDescription = contentDescription,
      contentScale = ContentScale.Crop,
      modifier = modifier,
    )
  } else {
    Image(
      painter = painterResource(id = R.drawable.img_album_placeholder),
      contentDescription = contentDescription,
      contentScale = ContentScale.Crop,
      modifier = modifier,
    )
  }
}
