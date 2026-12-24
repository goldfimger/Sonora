package com.example.core.lyrics

import com.example.domain.model.LrcLine
import java.io.File

data class AutoLoadedLyrics(
  val fileName: String,
  val lines: List<LrcLine>,
)

object LrcAutoLoader {
  /**
   * Automatically looks for a matching `<audioBaseName>.lrc` file inside the exact same
   * directory as [audioFilePath]. Matches case-insensitively across `.lrc` / `.LRC`.
   */
  fun findMatchingLrcFile(audioFilePath: String): File? {
    if (audioFilePath.isBlank()) return null
    val audioFile = File(audioFilePath)
    val parentDir = audioFile.parentFile ?: return null
    if (!parentDir.exists() || !parentDir.isDirectory) return null

    val baseName = audioFile.nameWithoutExtension
    if (baseName.isBlank()) return null

    // Fast path: exact lowercase/uppercase extension check
    val exactLower = File(parentDir, "$baseName.lrc")
    if (exactLower.isFile && exactLower.canRead()) return exactLower

    val exactUpper = File(parentDir, "$baseName.LRC")
    if (exactUpper.isFile && exactUpper.canRead()) return exactUpper

    // Case-insensitive directory scan for custom ROM / SD card casing differences
    return parentDir.listFiles()?.firstOrNull { candidate ->
      candidate.isFile &&
        candidate.canRead() &&
        candidate.extension.equals("lrc", ignoreCase = true) &&
        candidate.nameWithoutExtension.equals(baseName, ignoreCase = true)
    }
  }

  fun loadForAudioPath(audioFilePath: String?): AutoLoadedLyrics? {
    if (audioFilePath.isNullOrBlank()) return null
    val lrcFile = findMatchingLrcFile(audioFilePath) ?: return null
    val content = runCatching { lrcFile.readText() }.getOrNull() ?: return null
    val lines = LrcParser.parse(content)
    if (lines.isEmpty()) return null
    return AutoLoadedLyrics(fileName = lrcFile.name, lines = lines)
  }

  fun loadForContentUri(context: android.content.Context, lrcUriString: String?): AutoLoadedLyrics? {
    if (lrcUriString.isNullOrBlank()) return null
    val uri = runCatching { android.net.Uri.parse(lrcUriString) }.getOrNull() ?: return null
    val content =
      runCatching {
          context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }
        .getOrNull() ?: return null
    val lines = LrcParser.parse(content)
    if (lines.isEmpty()) return null
    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "lyrics.lrc"
    return AutoLoadedLyrics(fileName = name, lines = lines)
  }
}
