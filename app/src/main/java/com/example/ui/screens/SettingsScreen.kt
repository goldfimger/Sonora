package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.compat.DeviceCompat
import com.example.core.preferences.UserPreferences
import com.example.domain.model.DecoderTier
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.FormatSupport
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
  preferences: UserPreferences,
  diagnostics: DeviceDiagnostics?,
  hasAudioPermission: Boolean,
  hasNotificationPermission: Boolean,
  onThemeModeChange: (ThemeMode) -> Unit,
  onDynamicColorChange: (Boolean) -> Unit,
  onGaplessChange: (Boolean) -> Unit,
  onCrossfadeChange: (Int) -> Unit,
  onRequestAudioPermission: () -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onOpenAudioLab: () -> Unit,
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
    item { SectionHeader(title = "Appearance") }
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text("Theme mode", style = MaterialTheme.typography.titleSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
              FilterChip(
                selected = preferences.themeMode == mode,
                onClick = { onThemeModeChange(mode) },
                label = { Text(mode.label) },
                modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}"),
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Dynamic Color (Material You)", style = MaterialTheme.typography.bodyMedium)
              Text(
                text =
                  if (DeviceCompat.supportsDynamicColor()) "Available on Android 12+"
                  else "Requires Android 12 or newer",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = preferences.dynamicColor,
              onCheckedChange = onDynamicColorChange,
              enabled = DeviceCompat.supportsDynamicColor(),
              modifier = Modifier.testTag("settings_dynamic_color_switch"),
            )
          }
        }
      }
    }

    item { SectionHeader(title = "Playback Preferences") }
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Gapless playback", style = MaterialTheme.typography.bodyMedium)
              Text(
                text = "Seamless transitions when supported by decoder",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = preferences.gaplessEnabled,
              onCheckedChange = onGaplessChange,
              modifier = Modifier.testTag("settings_gapless_switch"),
            )
          }
          Column {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("Optional crossfade", style = MaterialTheme.typography.bodyMedium)
              Text(
                text = if (preferences.crossfadeSeconds == 0) "Off" else "${preferences.crossfadeSeconds}s",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Slider(
              value = preferences.crossfadeSeconds.toFloat(),
              onValueChange = { onCrossfadeChange(it.toInt()) },
              valueRange = 0f..12f,
              steps = 11,
              modifier = Modifier.fillMaxWidth().testTag("settings_crossfade_slider"),
            )
          }
        }
      }
    }

    item { SectionHeader(title = "Permissions") }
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
          PermissionRow(
            title = "Audio Library (${DeviceCompat.requiredAudioPermission().substringAfterLast('.')})",
            granted = hasAudioPermission,
            onRequest = onRequestAudioPermission,
            buttonTag = "settings_audio_permission_button",
          )
          PermissionRow(
            title = "Media Notifications (POST_NOTIFICATIONS)",
            granted = hasNotificationPermission,
            onRequest = onRequestNotificationPermission,
            buttonTag = "settings_notif_permission_button",
          )
        }
      }
    }

    item {
      Card(
        onClick = onOpenAudioLab,
        modifier = Modifier.fillMaxWidth().testTag("settings_open_audio_lab_card"),
        shape = RoundedCornerShape(18.dp),
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
          ),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Open Audio Lab Diagnostics",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Deep-thinking advisor for ROM codecs & Exynos 850 tuning",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    if (diagnostics != null) {
      item { SectionHeader(title = "Device Info") }
      item { DeviceInfoCard(diagnostics = diagnostics) }

      item { SectionHeader(title = "Audio Format & Decoder Matrix") }
      items(diagnostics.formatSupportList, key = { it.formatName }) { format ->
        FormatSupportRow(format = format)
      }
    }
  }
}

@Composable
private fun DeviceInfoCard(diagnostics: DeviceDiagnostics) {
  val nativeCount = diagnostics.formatSupportList.count { it.hardwareOrPlatformDecoder }
  val totalFormats = diagnostics.formatSupportList.size
  val effects = diagnostics.effectCapabilities

  Card(
    modifier = Modifier.fillMaxWidth().testTag("settings_device_info_card"),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Outlined.Memory,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "${diagnostics.manufacturer} ${diagnostics.model}",
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        StatusPill(
          text = "API ${diagnostics.sdkInt}",
          containerColor = MaterialTheme.colorScheme.tertiaryContainer,
          contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SettingsMetric(
          label = "ROM",
          value = diagnostics.romFlavorHint,
          modifier = Modifier.weight(1f),
        )
        SettingsMetric(
          label = "RAM",
          value =
            "${"%.1f".format(diagnostics.totalRamGb)} GB" +
              if (diagnostics.isLowRamDevice) " · Low" else "",
          modifier = Modifier.weight(1f),
        )
        SettingsMetric(
          label = "Codecs",
          value = "$nativeCount/$totalFormats native",
          modifier = Modifier.weight(1f),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingsEffectChip("EQ", effects.equalizerSupported)
        SettingsEffectChip("Bass", effects.bassBoostSupported)
        SettingsEffectChip("Virt", effects.virtualizerSupported)
        SettingsEffectChip("Loud", effects.loudnessEnhancerSupported)
      }
    }
  }
}

@Composable
private fun SettingsMetric(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun SettingsEffectChip(label: String, supported: Boolean) {
  StatusPill(
    text = if (supported) "$label ✓" else "$label · DSP",
    containerColor =
      if (supported) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
      else MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor =
      if (supported) MaterialTheme.colorScheme.onPrimaryContainer
      else MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

@Composable
private fun PermissionRow(
  title: String,
  granted: Boolean,
  onRequest: () -> Unit,
  buttonTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyMedium)
      Text(
        text = if (granted) "Granted" else "Not granted",
        style = MaterialTheme.typography.labelSmall,
        color =
          if (granted) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.secondary,
      )
    }
    if (!granted) {
      Spacer(modifier = Modifier.width(8.dp))
      Button(onClick = onRequest, modifier = Modifier.testTag(buttonTag)) { Text("Allow") }
    }
  }
}

@Composable
private fun FormatSupportRow(format: FormatSupport) {
  val containerColor =
    when {
      format.hardwareOrPlatformDecoder -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
      format.decoderTier == DecoderTier.OPTIONAL_FFMPEG ->
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
      else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
  val contentColor =
    when {
      format.hardwareOrPlatformDecoder -> MaterialTheme.colorScheme.onPrimaryContainer
      format.decoderTier == DecoderTier.OPTIONAL_FFMPEG ->
        MaterialTheme.colorScheme.onSecondaryContainer
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${format.formatName} (${format.extensions})",
          style = MaterialTheme.typography.titleSmall,
        )
        StatusPill(
          text = if (format.hardwareOrPlatformDecoder) "MediaCodec ✓" else format.decoderTier.label,
          containerColor = containerColor,
          contentColor = contentColor,
        )
      }
      Text(
        text = "${format.mimeType} · ${format.notes}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
