package com.example.data.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull

class AudioDiagnosticsRepository {
  // High-thinking model explicitly configured with ThinkingLevel.HIGH and no maxOutputTokens.
  private val diagnosticsModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-4-carbon",
      generationConfig =
        generationConfig {
          thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.HIGH }
        },
      systemInstruction =
        content {
          text(
            "You are Sonora Audio Lab, a senior Android Audio Systems Engineer specializing in " +
              "Media3 ExoPlayer, MediaSessionService, AOSP/LineageOS/Evolution X/crDroid/One UI " +
              "compatibility, MediaCodec & FFmpeg fallback architectures, AudioEffect DSP tuning, " +
              "and Exynos 850 / 3 GB RAM performance optimization. " +
              "Give concise, accurate, vendor-neutral engineering recommendations. " +
              "Never suggest proprietary Samsung SDKs, root-only hacks, or unauthorized online lyrics scraping."
          )
        },
    )
  }

  fun analyzeStream(prompt: String): Flow<String> {
    return diagnosticsModel.generateContentStream(prompt).mapNotNull { chunk ->
      chunk.text?.takeIf { it.isNotEmpty() }
    }
  }
}
