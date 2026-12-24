package com.example.core.compat

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaCodecList
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.domain.model.AudioEffectCapabilities
import com.example.domain.model.DecoderTier
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.FormatSupport
import java.util.UUID

object DeviceCompat {
  private val UUID_EQUALIZER = UUID.fromString("0bed4300-ddd6-11db-8f34-0002a5d5c51b")
  private val UUID_BASS_BOOST = UUID.fromString("0634f220-ddd4-11db-a0fc-0002a5d5c51b")
  private val UUID_VIRTUALIZER = UUID.fromString("37cc2c00-dddd-11db-8577-0002a5d5c51b")
  private val UUID_LOUDNESS_ENHANCER = UUID.fromString("fe3199be-aed0-413f-87bb-11260eb63cf1")

  fun requiredAudioPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      Manifest.permission.READ_MEDIA_AUDIO
    } else {
      Manifest.permission.READ_EXTERNAL_STORAGE
    }

  fun hasAudioPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, requiredAudioPermission()) ==
      PackageManager.PERMISSION_GRANTED

  fun hasAllFilesAccess(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      Environment.isExternalStorageManager()
    } else {
      hasAudioPermission(context)
    }

  fun createAllFilesAccessIntent(context: Context): Intent {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val perApp =
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
          data = Uri.parse("package:${context.packageName}")
        }
      if (perApp.resolveActivity(context.packageManager) != null) perApp
      else Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
    } else {
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.parse("package:${context.packageName}")
      }
    }
  }

  fun requiresNotificationPermission(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

  fun hasNotificationPermission(context: Context): Boolean =
    if (requiresNotificationPermission()) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }

  fun supportsDynamicColor(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

  fun probeAudioEffects(): AudioEffectCapabilities {
    return try {
      val effects = AudioEffect.queryEffects().orEmpty()
      val types = effects.map { it.type }.toSet()
      AudioEffectCapabilities(
        equalizerSupported = UUID_EQUALIZER in types,
        bassBoostSupported = UUID_BASS_BOOST in types,
        virtualizerSupported = UUID_VIRTUALIZER in types,
        loudnessEnhancerSupported = UUID_LOUDNESS_ENHANCER in types,
      )
    } catch (_: Throwable) {
      AudioEffectCapabilities(
        equalizerSupported = false,
        bassBoostSupported = false,
        virtualizerSupported = false,
        loudnessEnhancerSupported = false,
      )
    }
  }

  private fun querySupportedAudioMimeTypes(): Set<String> {
    return try {
      val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
      codecList.codecInfos
        .filter { !it.isEncoder }
        .flatMap { info -> info.supportedTypes.asIterable() }
        .map { it.lowercase() }
        .filter { it.startsWith("audio/") }
        .toSet()
    } catch (_: Throwable) {
      emptySet()
    }
  }

  fun probeAudioFormats(): List<FormatSupport> {
    val mimeTypes = querySupportedAudioMimeTypes()
    fun hasAny(vararg candidates: String): Boolean = candidates.any { it.lowercase() in mimeTypes }

    return listOf(
      FormatSupport(
        formatName = "MP3",
        extensions = ".mp3",
        mimeType = "audio/mpeg",
        hardwareOrPlatformDecoder = hasAny("audio/mpeg"),
        decoderTier = DecoderTier.NATIVE_ANDROID,
        notes = "Universal platform decoder across AOSP and One UI.",
      ),
      FormatSupport(
        formatName = "AAC / M4A",
        extensions = ".aac, .m4a",
        mimeType = "audio/mp4a-latm",
        hardwareOrPlatformDecoder = hasAny("audio/mp4a-latm", "audio/aac"),
        decoderTier = DecoderTier.NATIVE_ANDROID,
        notes = "Native LC/HE-AAC support via MediaCodec.",
      ),
      FormatSupport(
        formatName = "FLAC",
        extensions = ".flac",
        mimeType = "audio/flac",
        hardwareOrPlatformDecoder = hasAny("audio/flac"),
        decoderTier = DecoderTier.NATIVE_ANDROID,
        notes = "Lossless native decoding supported since Android 3.1+.",
      ),
      FormatSupport(
        formatName = "WAV (PCM)",
        extensions = ".wav",
        mimeType = "audio/raw",
        hardwareOrPlatformDecoder = hasAny("audio/raw"),
        decoderTier = DecoderTier.NATIVE_ANDROID,
        notes = "Uncompressed PCM; low CPU overhead on Exynos 850.",
      ),
      FormatSupport(
        formatName = "OGG Vorbis",
        extensions = ".ogg",
        mimeType = "audio/vorbis",
        hardwareOrPlatformDecoder = hasAny("audio/vorbis"),
        decoderTier = DecoderTier.NATIVE_ANDROID,
        notes = "Standard AOSP open codec.",
      ),
      FormatSupport(
        formatName = "Opus",
        extensions = ".opus, .ogg",
        mimeType = "audio/opus",
        hardwareOrPlatformDecoder = hasAny("audio/opus"),
        decoderTier = DecoderTier.NATIVE_ANDROID,
        notes = "Modern low-bitrate transparency; native on Android 5.0+.",
      ),
      FormatSupport(
        formatName = "ALAC",
        extensions = ".m4a, .alac",
        mimeType = "audio/alac",
        hardwareOrPlatformDecoder = hasAny("audio/alac"),
        decoderTier = DecoderTier.OPTIONAL_FFMPEG,
        notes = "Container shares .m4a with AAC; detect codec by track header, fallback via FFmpeg.",
      ),
      FormatSupport(
        formatName = "AIFF",
        extensions = ".aiff, .aif",
        mimeType = "audio/x-aiff",
        hardwareOrPlatformDecoder = hasAny("audio/x-aiff", "audio/aiff"),
        decoderTier = DecoderTier.OPTIONAL_FFMPEG,
        notes = "Handled via Media3 extractor or FFmpeg fallback.",
      ),
      FormatSupport(
        formatName = "WMA",
        extensions = ".wma",
        mimeType = "audio/x-ms-wma",
        hardwareOrPlatformDecoder = hasAny("audio/x-ms-wma", "audio/wma"),
        decoderTier = DecoderTier.OPTIONAL_FFMPEG,
        notes = "Rarely included in AOSP ROMs; requires optional FFmpeg extension.",
      ),
      FormatSupport(
        formatName = "APE (Monkey's)",
        extensions = ".ape",
        mimeType = "audio/x-ape",
        hardwareOrPlatformDecoder = hasAny("audio/x-ape", "audio/ape"),
        decoderTier = DecoderTier.OPTIONAL_FFMPEG,
        notes = "CPU-heavy decode; optional FFmpeg decoder with warning on 3 GB RAM.",
      ),
      FormatSupport(
        formatName = "MIDI",
        extensions = ".mid, .midi",
        mimeType = "audio/midi",
        hardwareOrPlatformDecoder = hasAny("audio/midi", "audio/sp-midi"),
        decoderTier = DecoderTier.SYNTH_OPTIONAL,
        notes = "Optional platform synthesizer or Media3 MIDI extension.",
      ),
    )
  }

  private fun detectRomHint(): String {
    val display = Build.DISPLAY.orEmpty()
    val fingerprint = Build.FINGERPRINT.orEmpty()
    val combined = "$display $fingerprint".lowercase()
    return when {
      "lineage" in combined -> "LineageOS"
      "evolution" in combined -> "Evolution X"
      "crdroid" in combined -> "crDroid"
      "samsung" in Build.MANUFACTURER.lowercase() && "aosp" !in combined -> "Samsung / One UI"
      "aosp" in combined -> "AOSP / Custom ROM"
      else -> "Generic Android (${Build.BRAND})"
    }
  }

  fun collectDiagnostics(context: Context): DeviceDiagnostics {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    activityManager?.getMemoryInfo(memInfo)
    val totalRamGb =
      if (memInfo.totalMem > 0L) memInfo.totalMem.toFloat() / (1024f * 1024f * 1024f) else 0f

    return DeviceDiagnostics(
      manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() },
      model = Build.MODEL.orEmpty(),
      androidRelease = Build.VERSION.RELEASE.orEmpty(),
      sdkInt = Build.VERSION.SDK_INT,
      buildDisplay = Build.DISPLAY.orEmpty(),
      totalRamGb = totalRamGb,
      isLowRamDevice = activityManager?.isLowRamDevice == true || (totalRamGb in 0.1f..3.5f),
      dynamicColorSupported = supportsDynamicColor(),
      romFlavorHint = detectRomHint(),
      effectCapabilities = probeAudioEffects(),
      formatSupportList = probeAudioFormats(),
    )
  }
}
