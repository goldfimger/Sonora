package com.example.core.audio

import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.Manifest
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

const val VISUALIZER_BAR_COUNT = 18

/**
 * Real FFT audio visualizer bound to MediaPlayer's audioSessionId. Groups FFT bins on a musical
 * logarithmic curve, mirrors bass energy toward the center, and applies fast-attack / smooth-decay
 * damping so bars pulse cleanly with the track's rhythm instead of jittering randomly.
 */
class AudioVisualizerEngine(private val context: Context) {
  private var visualizer: Visualizer? = null
  private var attachedSessionId: Int = 0
  private var smoothedBars = FloatArray(VISUALIZER_BAR_COUNT)
  private var runningPeak = 18f

  private val _barLevels = MutableStateFlow(FloatArray(VISUALIZER_BAR_COUNT))
  val barLevels: StateFlow<FloatArray> = _barLevels.asStateFlow()

  private val _hasRealFft = MutableStateFlow(false)
  val hasRealFft: StateFlow<Boolean> = _hasRealFft.asStateFlow()

  fun hasPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
      PackageManager.PERMISSION_GRANTED

  fun attach(audioSessionId: Int, active: Boolean) {
    if (!active || audioSessionId <= 0 || !hasPermission()) {
      detach()
      return
    }
    if (attachedSessionId == audioSessionId && visualizer != null) {
      runCatching { visualizer?.enabled = true }
      return
    }
    detach()
    runCatching {
      val sizes = Visualizer.getCaptureSizeRange()
      val preferredSize = 256.coerceIn(sizes[0], sizes[1])
      val maxRate = Visualizer.getMaxCaptureRate()
      val captureRate = (maxRate / 2).coerceAtMost(20_000).coerceAtLeast(1_000)

      visualizer =
        Visualizer(audioSessionId).apply {
          captureSize = preferredSize
          setDataCaptureListener(
            object : Visualizer.OnDataCaptureListener {
              override fun onWaveFormDataCapture(
                v: Visualizer?,
                waveform: ByteArray?,
                samplingRate: Int,
              ) = Unit

              override fun onFftDataCapture(
                v: Visualizer?,
                fft: ByteArray?,
                samplingRate: Int,
              ) {
                if (fft != null && fft.size >= 4) {
                  processFft(fft)
                }
              }
            },
            captureRate,
            false,
            true,
          )
          enabled = true
        }
      attachedSessionId = audioSessionId
      _hasRealFft.value = true
    }.onFailure {
      detach()
    }
  }

  private fun processFft(fft: ByteArray) {
    val numBins = fft.size / 2
    if (numBins < 4) return

    val halfBars = VISUALIZER_BAR_COUNT / 2
    val rawHalf = FloatArray(halfBars)
    var framePeak = 0f

    // Group FFT bins logarithmically: low bass energy -> center, mids/highs -> edges.
    for (b in 0 until halfBars) {
      val t0 = b.toDouble() / halfBars
      val t1 = (b + 1).toDouble() / halfBars
      val startBin = (1 + (Math.pow(numBins.toDouble() - 1.0, t0) - 1.0)).toInt().coerceIn(1, numBins - 1)
      val endBin = (1 + (Math.pow(numBins.toDouble() - 1.0, t1) - 1.0)).toInt().coerceIn(startBin + 1, numBins)

      var sum = 0f
      var count = 0
      for (k in startBin until endBin) {
        val idx = k * 2
        if (idx + 1 >= fft.size) break
        val re = fft[idx].toFloat()
        val im = fft[idx + 1].toFloat()
        sum += hypot(re, im)
        count++
      }
      val avg = if (count > 0) sum / count else 0f
      val compressed = ln(1f + avg) * 8f
      rawHalf[b] = compressed
      if (compressed > framePeak) framePeak = compressed
    }

    // Slow adaptive gain control so quiet & loud songs both move rhythmically.
    runningPeak =
      if (framePeak > runningPeak) runningPeak * 0.65f + framePeak * 0.35f
      else (runningPeak * 0.96f).coerceAtLeast(10f)

    val next = FloatArray(VISUALIZER_BAR_COUNT)
    for (b in 0 until halfBars) {
      val normalized = (rawHalf[b] / runningPeak).coerceIn(0.06f, 1f)
      // Mirror symmetrically: bass (b=0) at center bars, highs at outer edges.
      val leftIdx = halfBars - 1 - b
      val rightIdx = halfBars + b

      val prevL = smoothedBars[leftIdx]
      val smoothedL =
        if (normalized > prevL) prevL + (normalized - prevL) * 0.62f
        else prevL + (normalized - prevL) * 0.18f

      val prevR = smoothedBars[rightIdx]
      val smoothedR =
        if (normalized > prevR) prevR + (normalized - prevR) * 0.62f
        else prevR + (normalized - prevR) * 0.18f

      next[leftIdx] = smoothedL
      next[rightIdx] = smoothedR
    }
    smoothedBars = next
    _barLevels.value = next.copyOf()
  }

  fun detach() {
    _hasRealFft.value = false
    runCatching {
      visualizer?.enabled = false
      visualizer?.release()
    }
    visualizer = null
    attachedSessionId = 0
    smoothedBars = FloatArray(VISUALIZER_BAR_COUNT)
    runningPeak = 18f
    _barLevels.value = FloatArray(VISUALIZER_BAR_COUNT)
  }

  companion object {
    /**
     * Smooth, musical tempo-locked fallback envelope (used only when RECORD_AUDIO is denied or
     * during YouTube Music streaming where Android restricts cross-process FFT capture).
     */
    fun computeRhythmicEnvelope(positionMs: Long, barCount: Int = VISUALIZER_BAR_COUNT): FloatArray {
      val seconds = positionMs / 1000.0
      val bpm = 118.0
      val beatPhase = (seconds * bpm / 60.0) % 1.0
      // Sharp kick attack with smooth exponential falloff.
      val kickPulse = Math.pow(1.0 - beatPhase, 2.4).toFloat()
      val halfBar = ((seconds * bpm / 120.0) % 1.0)
      val offBeat = Math.pow(1.0 - halfBar, 3.0).toFloat() * 0.6f

      val result = FloatArray(barCount)
      val center = (barCount - 1) / 2f
      for (i in 0 until barCount) {
        val distNorm = abs(i - center) / center.coerceAtLeast(1f)
        val bassWeight = 1f - distNorm * 0.72f
        val shimmer = abs(sin((seconds * 3.1 + i * 0.48))).toFloat()
        val level =
          (0.10f + kickPulse * 0.68f * bassWeight + offBeat * 0.28f * (1f - bassWeight) + shimmer * 0.16f)
            .coerceIn(0.08f, 0.96f)
        result[i] = level
      }
      return result
    }
  }
}
