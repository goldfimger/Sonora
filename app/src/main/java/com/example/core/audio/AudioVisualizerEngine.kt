package com.example.core.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.sin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

const val VISUALIZER_BAR_COUNT = 24

/**
 * AOSP / LineageOS Pulse-inspired real-time FFT audio analyzer. Uses a 1024-sample FFT capture at
 * ~30 Hz (when supported by device), applies a decibel noise-floor gate with bass/kick emphasis,
 * and falls back to global audio session 0 when permitted so even YouTube Music streams can drive
 * real beat-synchronized waves.
 */
class AudioVisualizerEngine(private val context: Context) {
  private var visualizer: Visualizer? = null
  private var attachedSessionId: Int = Int.MIN_VALUE
  private var noiseFloorDb = 14f
  private var peakDb = 48f

  private val _barLevels = MutableStateFlow(FloatArray(VISUALIZER_BAR_COUNT))
  val barLevels: StateFlow<FloatArray> = _barLevels.asStateFlow()

  private val _hasRealFft = MutableStateFlow(false)
  val hasRealFft: StateFlow<Boolean> = _hasRealFft.asStateFlow()

  @Volatile var latestTargets: FloatArray = FloatArray(VISUALIZER_BAR_COUNT)
    private set

  @Volatile var isCapturingRealFft: Boolean = false
    private set

  fun hasPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
      PackageManager.PERMISSION_GRANTED

  fun attach(audioSessionId: Int, active: Boolean) {
    if (!active || !hasPermission()) {
      detach()
      return
    }
    // Prefer specific MediaPlayer session ID; use 0 (output mix) only if no local session is active.
    val targetSession = if (audioSessionId > 0) audioSessionId else 0
    if (attachedSessionId == targetSession && visualizer != null) {
      runCatching { visualizer?.enabled = true }
      return
    }
    detach()
    val attached = tryCreateVisualizer(targetSession)
    if (!attached && targetSession != 0) {
      tryCreateVisualizer(0)
    }
  }

  private fun tryCreateVisualizer(sessionId: Int): Boolean {
    return runCatching {
      val sizes = Visualizer.getCaptureSizeRange()
      val preferredSize = 1024.coerceIn(sizes[0], sizes[1])
      val maxRate = Visualizer.getMaxCaptureRate()
      val captureRate = maxRate.coerceAtMost(30_000).coerceAtLeast(10_000)

      val v =
        Visualizer(sessionId).apply {
          captureSize = preferredSize
          scalingMode = Visualizer.SCALING_MODE_NORMALIZED
          setDataCaptureListener(
            object : Visualizer.OnDataCaptureListener {
              override fun onWaveFormDataCapture(
                vis: Visualizer?,
                waveform: ByteArray?,
                samplingRate: Int,
              ) = Unit

              override fun onFftDataCapture(
                vis: Visualizer?,
                fft: ByteArray?,
                samplingRate: Int,
              ) {
                if (fft != null && fft.size >= 8) {
                  processAospFft(fft)
                }
              }
            },
            captureRate,
            false,
            true,
          )
          enabled = true
        }
      visualizer = v
      attachedSessionId = sessionId
      isCapturingRealFft = true
      _hasRealFft.value = true
      true
    }.getOrElse {
      detach()
      false
    }
  }

  private fun processAospFft(fft: ByteArray) {
    val numBins = fft.size / 2
    if (numBins < 8) return

    val barCount = VISUALIZER_BAR_COUNT
    val halfBars = barCount / 2
    val rawDb = FloatArray(halfBars)
    var frameMaxDb = 0f

    // Group FFT bins on a musical frequency curve: sub-bass/kick -> center, vocals/highs -> edges.
    for (b in 0 until halfBars) {
      val t0 = b.toDouble() / halfBars
      val t1 = (b + 1).toDouble() / halfBars
      val maxUsableBin = (numBins * 0.72).toInt().coerceAtLeast(halfBars + 2)
      val startBin =
        (1 + Math.pow(maxUsableBin.toDouble() - 1.0, t0 * 1.15).toInt()).coerceIn(1, numBins - 1)
      val endBin =
        (1 + Math.pow(maxUsableBin.toDouble() - 1.0, t1 * 1.15).toInt()).coerceIn(startBin + 1, numBins)

      var maxMag = 0f
      var sumMag = 0f
      var count = 0
      for (k in startBin until endBin) {
        val idx = k * 2
        if (idx + 1 >= fft.size) break
        val re = fft[idx].toFloat()
        val im = fft[idx + 1].toFloat()
        val mag = hypot(re, im)
        if (mag > maxMag) maxMag = mag
        sumMag += mag
        count++
      }
      // Blend peak & mean for punchy transients without single-bin jitter.
      val blended = if (count > 0) (maxMag * 0.65f + (sumMag / count) * 0.35f) else 0f
      val db = if (blended > 0.5f) (20f * log10(blended.toDouble()).toFloat()) else 0f
      // Mild bass emphasis for authentic AOSP kick response.
      val bassBoost = if (b <= 2) 1.12f else 1f
      val weighted = db * bassBoost
      rawDb[b] = weighted
      if (weighted > frameMaxDb) frameMaxDb = weighted
    }

    // Track dynamic range slowly so both soft acoustic songs and loud EDM move naturally.
    peakDb =
      if (frameMaxDb > peakDb) peakDb * 0.55f + frameMaxDb * 0.45f
      else (peakDb * 0.992f).coerceAtLeast(noiseFloorDb + 20f)
    val span = (peakDb - noiseFloorDb).coerceAtLeast(16f)

    // Compute bass punch factor from lowest 3 bands to give the entire wave a cohesive beat lift.
    val bassAvg = (rawDb[0] + rawDb[1] + rawDb[2]) / 3f
    val bassEnergy = ((bassAvg - noiseFloorDb) / span).coerceIn(0f, 1f)

    val targets = FloatArray(barCount)
    for (b in 0 until halfBars) {
      val norm = ((rawDb[b] - noiseFloorDb) / span).coerceIn(0f, 1f)
      // Non-linear power curve exaggerates drum hits while keeping silence cleanly flat.
      val shaped = Math.pow(norm.toDouble(), 1.45).toFloat()
      val withBeatLift = (shaped * 0.85f + bassEnergy * (1f - b.toFloat() / halfBars) * 0.25f)
        .coerceIn(0.03f, 1f)

      val leftIdx = halfBars - 1 - b
      val rightIdx = halfBars + b
      targets[leftIdx] = withBeatLift
      targets[rightIdx] = withBeatLift
    }

    latestTargets = targets
    _barLevels.value = targets
  }

  fun detach() {
    isCapturingRealFft = false
    _hasRealFft.value = false
    runCatching {
      visualizer?.enabled = false
      visualizer?.release()
    }
    visualizer = null
    attachedSessionId = Int.MIN_VALUE
    val zeros = FloatArray(VISUALIZER_BAR_COUNT)
    latestTargets = zeros
    _barLevels.value = zeros
  }

  companion object {
    /**
     * Smooth 60fps rhythmic wave envelope driven by monotonic frame time (used only when
     * RECORD_AUDIO permission is denied or a ROM blocks session capture).
     */
    fun computeSmoothBeatWave(timeSec: Double, barCount: Int = VISUALIZER_BAR_COUNT): FloatArray {
      val bpm = 116.0
      val beat = (timeSec * bpm / 60.0) % 1.0
      // Crisp kick attack + natural exponential decay.
      val kick = Math.pow(1.0 - beat, 2.8).toFloat()
      val subBeat = (timeSec * bpm / 30.0) % 1.0
      val snare = Math.pow(1.0 - subBeat, 3.6).toFloat() * 0.35f

      val out = FloatArray(barCount)
      val center = (barCount - 1) / 2f
      for (i in 0 until barCount) {
        val dist = abs(i - center) / center.coerceAtLeast(1f)
        val arch = 1f - dist * dist * 0.72f
        val ripple = (0.5f + 0.5f * sin(timeSec * 4.2 - dist * 4.0).toFloat())
        val value = (0.06f + (kick * 0.66f + snare + ripple * 0.22f) * arch).coerceIn(0.05f, 0.96f)
        out[i] = value
      }
      return out
    }
  }
}
