package com.example.data.youtube

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class YouTubeMetadata(
  val normalizedUrl: String,
  val title: String,
  val artist: String,
  val thumbnailUrl: String?,
  val itemType: String,
)

object YouTubeMusicHelper {
  const val YOUTUBE_MUSIC_PACKAGE = "com.google.android.apps.youtube.music"
  private val URL_REGEX = Regex("""https?://[^\s<>"']+""")

  private val ALLOWED_HOSTS =
    setOf(
      "music.youtube.com",
      "www.youtube.com",
      "youtube.com",
      "m.youtube.com",
      "youtu.be",
    )

  fun extractYouTubeUrl(rawText: String): String? {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) return null
    val candidate = URL_REGEX.find(trimmed)?.value ?: trimmed
    val cleaned = candidate.trimEnd('.', ',', ')', ']', ';', '!', '"', '\'')
    return normalizeToMusicUrl(cleaned)
  }

  fun normalizeToMusicUrl(rawUrl: String): String? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return null
    val withScheme =
      when {
        trimmed.startsWith("https://", ignoreCase = true) -> trimmed
        trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
        else -> "https://$trimmed"
      }
    val uri = runCatching { Uri.parse(withScheme) }.getOrNull() ?: return null
    val host = uri.host?.lowercase() ?: return null
    if (host !in ALLOWED_HOSTS) return null

    if (host == "youtu.be") {
      val videoId = uri.lastPathSegment?.takeIf { it.isNotBlank() } ?: return null
      val encodedId = URLEncoder.encode(videoId, "UTF-8")
      return "https://music.youtube.com/watch?v=$encodedId"
    }

    val videoId = uri.getQueryParameter("v")
    val listId = uri.getQueryParameter("list")
    return when {
      !videoId.isNullOrBlank() && !listId.isNullOrBlank() ->
        "https://music.youtube.com/watch?v=${URLEncoder.encode(videoId, "UTF-8")}&list=${URLEncoder.encode(listId, "UTF-8")}"
      !videoId.isNullOrBlank() ->
        "https://music.youtube.com/watch?v=${URLEncoder.encode(videoId, "UTF-8")}"
      !listId.isNullOrBlank() ->
        "https://music.youtube.com/playlist?list=${URLEncoder.encode(listId, "UTF-8")}"
      else -> {
        val path = uri.encodedPath.orEmpty().ifBlank { "/" }
        "https://music.youtube.com$path"
      }
    }
  }

  fun detectItemType(url: String): String {
    val lower = url.lowercase()
    return when {
      "playlist?list=" in lower && "watch?v=" !in lower -> "PLAYLIST"
      "/channel/" in lower || "/artist/" in lower -> "ARTIST"
      "/browse/" in lower -> "ALBUM"
      else -> "TRACK"
    }
  }

  fun buildSearchUrl(query: String): String {
    val encoded = URLEncoder.encode(query.trim(), "UTF-8")
    return "https://music.youtube.com/search?q=$encoded"
  }

  fun isYouTubeMusicInstalled(context: Context): Boolean {
    return try {
      context.packageManager.getPackageInfo(YOUTUBE_MUSIC_PACKAGE, 0)
      true
    } catch (_: PackageManager.NameNotFoundException) {
      false
    } catch (_: Throwable) {
      false
    }
  }

  fun openInYouTubeMusic(context: Context, url: String): Boolean {
    val normalized = normalizeToMusicUrl(url) ?: return false
    val uri = Uri.parse(normalized)
    val appIntent =
      Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage(YOUTUBE_MUSIC_PACKAGE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    try {
      context.startActivity(appIntent)
      return true
    } catch (_: ActivityNotFoundException) {
      // Fallback gracefully to browser / default HTTPS handler.
    }

    val browserIntent =
      Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return try {
      context.startActivity(browserIntent)
      true
    } catch (_: ActivityNotFoundException) {
      false
    }
  }

  suspend fun fetchOfficialMetadata(rawUrl: String): Result<YouTubeMetadata> =
    withContext(Dispatchers.IO) {
      val normalized =
        normalizeToMusicUrl(rawUrl)
          ?: return@withContext Result.failure(
            IllegalArgumentException("Enter a valid YouTube Music or YouTube URL.")
          )
      val itemType = detectItemType(normalized)

      // Query official YouTube oEmbed API (no scraping, no API key required).
      val oembedUrl =
        "https://www.youtube.com/oembed?url=${URLEncoder.encode(normalized, "UTF-8")}&format=json"

      val fetched =
        runCatching {
          val connection =
            (URL(oembedUrl).openConnection() as HttpURLConnection).apply {
              requestMethod = "GET"
              connectTimeout = 8_000
              readTimeout = 8_000
              setRequestProperty("Accept", "application/json")
            }
          try {
            if (connection.responseCode !in 200..299) {
              error("HTTP ${connection.responseCode}")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val title = json.optString("title").takeIf { it.isNotBlank() } ?: fallbackTitle(itemType)
            val author = json.optString("author_name").takeIf { it.isNotBlank() } ?: "YouTube Music"
            val thumb = json.optString("thumbnail_url").takeIf { it.isNotBlank() }
            YouTubeMetadata(
              normalizedUrl = normalized,
              title = title,
              artist = author,
              thumbnailUrl = thumb,
              itemType = itemType,
            )
          } finally {
            connection.disconnect()
          }
        }

      // Even if offline or playlist oEmbed is unavailable, return clean fallback metadata for the validated link.
      Result.success(
        fetched.getOrElse {
          YouTubeMetadata(
            normalizedUrl = normalized,
            title = fallbackTitle(itemType),
            artist = "YouTube Music",
            thumbnailUrl = null,
            itemType = itemType,
          )
        }
      )
    }

  private fun fallbackTitle(itemType: String): String =
    when (itemType) {
      "PLAYLIST" -> "Saved YouTube Music Playlist"
      "ALBUM" -> "Saved YouTube Music Album"
      "ARTIST" -> "Saved YouTube Music Artist"
      else -> "Saved YouTube Music Track"
    }
}
