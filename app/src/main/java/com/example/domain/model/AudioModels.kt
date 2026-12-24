package com.example.domain.model

enum class AudioSortOrder(val label: String) {
  TITLE_ASC("Title (A–Z)"),
  TITLE_DESC("Title (Z–A)"),
  ARTIST_ASC("Artist"),
  ALBUM_ASC("Album"),
  DATE_ADDED_DESC("Recently Added"),
  DURATION_DESC("Duration"),
}

enum class EqPreset(val label: String, val bandLevelsMb: List<Int>) {
  NORMAL("Normal", listOf(0, 0, 0, 0, 0)),
  POP("Pop", listOf(-150, 300, 450, 150, -100)),
  ROCK("Rock", listOf(450, 250, -150, 250, 450)),
  JAZZ("Jazz", listOf(300, 150, -150, 200, 350)),
  CLASSICAL("Classical", listOf(400, 200, -100, 200, 400)),
  CUSTOM("Custom", listOf(0, 0, 0, 0, 0)),
}

enum class DecoderTier(val label: String) {
  NATIVE_ANDROID("Android / Media3"),
  OPTIONAL_FFMPEG("FFmpeg Fallback"),
  SYNTH_OPTIONAL("Optional MIDI"),
}

data class FormatSupport(
  val formatName: String,
  val extensions: String,
  val mimeType: String,
  val hardwareOrPlatformDecoder: Boolean,
  val decoderTier: DecoderTier,
  val notes: String,
)

data class AudioEffectCapabilities(
  val equalizerSupported: Boolean,
  val bassBoostSupported: Boolean,
  val virtualizerSupported: Boolean,
  val loudnessEnhancerSupported: Boolean,
)

data class DeviceDiagnostics(
  val manufacturer: String,
  val model: String,
  val androidRelease: String,
  val sdkInt: Int,
  val buildDisplay: String,
  val totalRamGb: Float,
  val isLowRamDevice: Boolean,
  val dynamicColorSupported: Boolean,
  val romFlavorHint: String,
  val effectCapabilities: AudioEffectCapabilities,
  val formatSupportList: List<FormatSupport>,
)

data class LrcLine(val timestampMs: Long, val text: String)

data class AudioTrack(
  val id: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationMs: Long,
  val sizeBytes: Long,
  val folderId: String,
  val folderName: String,
  val extension: String,
  val mimeType: String,
  val contentUri: String,
  val lrcUri: String? = null,
)

data class AudioFolder(
  val id: String,
  val name: String,
  val relativePath: String,
  val treeUri: String,
  val tracks: List<AudioTrack>,
) {
  val trackCount: Int
    get() = tracks.size
}

