package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.preferences.UserPreferences
import com.example.domain.model.AudioEffectCapabilities
import com.example.domain.model.EqPreset
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill

private val BAND_LABELS = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")

@Composable
fun EqualizerScreen(
  preferences: UserPreferences,
  capabilities: AudioEffectCapabilities?,
  onSelectPreset: (EqPreset) -> Unit,
  onBandChange: (Int, Int) -> Unit,
  onBassBoostChange: (Int) -> Unit,
  onVirtualizerChange: (Int) -> Unit,
  onLoudnessChange: (Int) -> Unit,
  onReset: () -> Unit,
  contentPadding: PaddingValues,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = contentPadding.calculateBottomPadding() + 16.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Device AudioFX Probe",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text =
              "Detected via Android AudioEffect API. Unsupported hardware effects safely fall back without crashing on custom ROMs.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (capabilities != null) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CapabilityBadge("Equalizer", capabilities.equalizerSupported)
              CapabilityBadge("Bass Boost", capabilities.bassBoostSupported)
              CapabilityBadge("Virtualizer", capabilities.virtualizerSupported)
              CapabilityBadge("Loudness", capabilities.loudnessEnhancerSupported)
            }
          }
        }
      }
    }

    item {
      SectionHeader(title = "Presets (persisted in DataStore)", actionLabel = "Reset", onAction = onReset)
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        EqPreset.entries.forEach { preset ->
          FilterChip(
            selected = preferences.eqPreset == preset,
            onClick = { onSelectPreset(preset) },
            label = { Text(preset.label) },
            modifier = Modifier.testTag("eq_preset_${preset.name.lowercase()}"),
          )
        }
      }
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "5-Band Graphic Equalizer",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          BAND_LABELS.forEachIndexed { index, label ->
            val levelMb = preferences.eqBandLevelsMb.getOrElse(index) { 0 }
            val levelDb = levelMb / 100f
            Column {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(label, style = MaterialTheme.typography.labelMedium)
                Text(
                  text = "${if (levelDb >= 0) "+" else ""}${"%.1f".format(levelDb)} dB",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Slider(
                value = levelMb.toFloat(),
                onValueChange = { onBandChange(index, it.toInt()) },
                valueRange = -1500f..1500f,
                modifier = Modifier.fillMaxWidth().testTag("eq_band_slider_$index"),
              )
            }
          }
        }
      }
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Text(
            text = "Enhancement Modules",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          EffectSliderRow(
            label = "Bass Boost",
            valueText = "${preferences.bassBoostStrength / 10}%",
            value = preferences.bassBoostStrength.toFloat(),
            onValueChange = { onBassBoostChange(it.toInt()) },
            testTag = "eq_bass_boost_slider",
          )
          EffectSliderRow(
            label = "Virtualizer",
            valueText = "${preferences.virtualizerStrength / 10}%",
            value = preferences.virtualizerStrength.toFloat(),
            onValueChange = { onVirtualizerChange(it.toInt()) },
            testTag = "eq_virtualizer_slider",
          )
          EffectSliderRow(
            label = "Loudness Enhancer",
            valueText = "+${preferences.loudnessGainMb} mB",
            value = preferences.loudnessGainMb.toFloat(),
            onValueChange = { onLoudnessChange(it.toInt()) },
            testTag = "eq_loudness_slider",
          )
          OutlinedButton(
            onClick = onReset,
            modifier = Modifier.fillMaxWidth().testTag("eq_reset_button"),
          ) {
            Text("Reset Equalizer & Effects")
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(4.dp)) }
  }
}

@Composable
private fun CapabilityBadge(name: String, supported: Boolean) {
  StatusPill(
    text = if (supported) "$name: Native" else "$name: Fallback",
    containerColor =
      if (supported) MaterialTheme.colorScheme.primaryContainer
      else MaterialTheme.colorScheme.secondaryContainer,
    contentColor =
      if (supported) MaterialTheme.colorScheme.onPrimaryContainer
      else MaterialTheme.colorScheme.onSecondaryContainer,
  )
}

@Composable
private fun EffectSliderRow(
  label: String,
  valueText: String,
  value: Float,
  onValueChange: (Float) -> Unit,
  testTag: String,
) {
  Column {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(label, style = MaterialTheme.typography.bodyMedium)
      Text(
        text = valueText,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
      )
    }
    Slider(
      value = value,
      onValueChange = onValueChange,
      valueRange = 0f..1000f,
      modifier = Modifier.fillMaxWidth().testTag(testTag),
    )
  }
}
