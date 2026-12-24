package com.example.core.lyrics

import com.example.domain.model.LrcLine

object LrcParser {
  private val TIME_TAG_REGEX = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]")

  fun parse(rawText: String): List<LrcLine> {
    if (rawText.isBlank()) return emptyList()
    val parsed = mutableListOf<LrcLine>()

    rawText.lineSequence().forEach { rawLine ->
      val line = rawLine.trim()
      if (line.isEmpty()) return@forEach

      val matches = TIME_TAG_REGEX.findAll(line).toList()
      if (matches.isEmpty()) return@forEach

      val lyricText = line.replace(TIME_TAG_REGEX, "").trim()
      if (lyricText.isEmpty()) return@forEach

      matches.forEach { match ->
        val minutes = match.groupValues[1].toLongOrNull() ?: 0L
        val seconds = match.groupValues[2].toLongOrNull() ?: 0L
        val fractionStr = match.groupValues[3]
        val fractionMs =
          when (fractionStr.length) {
            1 -> (fractionStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fractionStr.toLongOrNull() ?: 0L) * 10L
            3 -> fractionStr.toLongOrNull() ?: 0L
            else -> 0L
          }
        val timestampMs = (minutes * 60_000L) + (seconds * 1_000L) + fractionMs
        parsed.add(LrcLine(timestampMs = timestampMs, text = lyricText))
      }
    }

    return parsed.sortedBy { it.timestampMs }
  }

  fun formatTimestamp(timestampMs: Long): String {
    val totalSeconds = (timestampMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
  }
}
