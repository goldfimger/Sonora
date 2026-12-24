package com.example.core.audio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import java.io.File
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class TrackTechnicalInfo(
  val durationMs: Long = 0L,
  val bitrateKbps: Int = 0,
  val sampleRateHz: Int = 0,
  val artist: String? = null,
  val album: String? = null,
  val mimeType: String? = null,
)

/**
 * Memory-safe LRU cache for embedded audio artwork thumbnails. Uses RGB_565 downsampled bitmaps
 * and caps memory at 3 MB so low-RAM (3 GB / Exynos 850) devices stay smooth and avoid LMK kills.
 */
object TrackArtworkCache {
  private const val MAX_CACHE_BYTES = 3 * 1024 * 1024 // 3 MB
  private const val THUMBNAIL_SIZE_PX = 128

  private val cache =
    object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
      override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

  private val noArtworkKeys: MutableSet<String> = Collections.synchronizedSet(HashSet())

  fun getCachedThumbnail(trackId: String): Bitmap? = cache.get(trackId)

  fun hasNoArtwork(trackId: String): Boolean = trackId in noArtworkKeys

  suspend fun loadThumbnail(trackId: String): Bitmap? {
    cache.get(trackId)?.let { return it }
    if (trackId in noArtworkKeys) return null

    return withContext(Dispatchers.IO) {
      cache.get(trackId)?.let { return@withContext it }
      if (trackId in noArtworkKeys) return@withContext null

      val file = File(trackId)
      if (!file.exists() || !file.isFile) {
        noArtworkKeys.add(trackId)
        return@withContext null
      }

      val bitmap = decodeEmbeddedArtwork(file.absolutePath, THUMBNAIL_SIZE_PX, useRgb565 = true)
      if (bitmap != null) {
        cache.put(trackId, bitmap)
      } else {
        noArtworkKeys.add(trackId)
      }
      bitmap
    }
  }

  suspend fun loadLargeArtwork(trackId: String, maxSizePx: Int = 512): Bitmap? =
    withContext(Dispatchers.IO) {
      val file = File(trackId)
      if (!file.exists() || !file.isFile) return@withContext null
      decodeEmbeddedArtwork(file.absolutePath, maxSizePx, useRgb565 = false)
    }

  suspend fun loadTechnicalInfo(trackId: String): TrackTechnicalInfo =
    withContext(Dispatchers.IO) {
      val file = File(trackId)
      if (!file.exists() || !file.isFile) return@withContext TrackTechnicalInfo()
      val retriever = MediaMetadataRetriever()
      try {
        retriever.setDataSource(file.absolutePath)
        val duration =
          retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        val bitrate =
          (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0) / 1000
        val sampleRate =
          retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0
        val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
        val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
        val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
        TrackTechnicalInfo(
          durationMs = duration,
          bitrateKbps = bitrate,
          sampleRateHz = sampleRate,
          artist = artist?.takeIf { it.isNotBlank() },
          album = album?.takeIf { it.isNotBlank() },
          mimeType = mime?.takeIf { it.isNotBlank() },
        )
      } catch (_: Throwable) {
        TrackTechnicalInfo()
      } finally {
        runCatching { retriever.release() }
      }
    }

  private fun decodeEmbeddedArtwork(
    filePath: String,
    targetSizePx: Int,
    useRgb565: Boolean,
  ): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(filePath)
      val bytes = retriever.embeddedPicture ?: return null
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

      var sampleSize = 1
      val halfW = bounds.outWidth / 2
      val halfH = bounds.outHeight / 2
      while (halfW / sampleSize >= targetSizePx && halfH / sampleSize >= targetSizePx) {
        sampleSize *= 2
      }

      val opts =
        BitmapFactory.Options().apply {
          inSampleSize = sampleSize
          inPreferredConfig = if (useRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }

  fun removeEntry(trackId: String) {
    cache.remove(trackId)
    noArtworkKeys.remove(trackId)
  }

  fun trim() {
    cache.trimToSize(MAX_CACHE_BYTES / 3)
  }

  fun clear() {
    cache.evictAll()
    noArtworkKeys.clear()
  }
}
