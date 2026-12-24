package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AudioLabUiState
import com.example.ui.components.StatusPill

private val SUGGESTED_PROMPTS =
  listOf(
    "Best Media3 buffer config for Exynos 850 & 3 GB RAM?",
    "How to detect ALAC vs AAC inside .m4a containers?",
    "Avoid AudioEffect conflicts on AOSP 15 & LineageOS",
    "5-band EQ curve for warm acoustic headphones",
  )

@Composable
fun AudioLabScreen(
  uiState: AudioLabUiState,
  onSubmitQuery: (String) -> Unit,
  onClear: () -> Unit,
  contentPadding: PaddingValues,
) {
  var query by remember { mutableStateOf("") }
  val isBusy = uiState is AudioLabUiState.Thinking || uiState is AudioLabUiState.Streaming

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
        shape = RoundedCornerShape(20.dp),
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.38f)
          ),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          StatusPill(
            text = stringResource(R.string.audio_lab_badge),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          )
          Text(
            text = stringResource(R.string.audio_lab_subtitle),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = stringResource(R.string.audio_lab_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SUGGESTED_PROMPTS.forEachIndexed { idx, prompt ->
          AssistChip(
            onClick = {
              query = prompt
              onSubmitQuery(prompt)
            },
            label = { Text(prompt) },
            modifier = Modifier.testTag("audio_lab_chip_$idx"),
          )
        }
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text(stringResource(R.string.audio_lab_hint)) },
          minLines = 2,
          maxLines = 5,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().testTag("audio_lab_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = { onSubmitQuery(query) },
            enabled = query.isNotBlank() && !isBusy,
            modifier = Modifier.weight(1f).testTag("audio_lab_send_button"),
          ) {
            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.audio_lab_send))
          }
          if (uiState !is AudioLabUiState.Idle) {
            OutlinedButton(
              onClick = onClear,
              modifier = Modifier.testTag("audio_lab_clear_button"),
            ) {
              Icon(Icons.Outlined.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Clear")
            }
          }
        }
      }
    }

    item {
      when (uiState) {
        AudioLabUiState.Idle -> {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          ) {
            Row(
              modifier = Modifier.padding(18.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text =
                  "Your live device context (ROM hint, API level, RAM, and AudioEffect capabilities) is attached automatically when analyzing queries.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        is AudioLabUiState.Thinking -> {
          Card(
            modifier = Modifier.fillMaxWidth().testTag("audio_lab_thinking_card"),
            shape = RoundedCornerShape(18.dp),
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          ) {
            Row(
              modifier = Modifier.padding(20.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
              Spacer(modifier = Modifier.width(14.dp))
              Column {
                Text(
                  text = stringResource(R.string.audio_lab_thinking),
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text = uiState.prompt,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        is AudioLabUiState.Streaming -> {
          AudioLabResponseCard(
            prompt = uiState.prompt,
            responseText = uiState.text,
            isStreaming = true,
          )
        }

        is AudioLabUiState.Success -> {
          AudioLabResponseCard(
            prompt = uiState.prompt,
            responseText = uiState.text,
            isStreaming = false,
          )
        }

        is AudioLabUiState.Error -> {
          Surface(
            modifier = Modifier.fillMaxWidth().testTag("audio_lab_error_card"),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer,
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "Analysis failed",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = uiState.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AudioLabResponseCard(prompt: String, responseText: String, isStreaming: Boolean) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("audio_lab_response_card"),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = prompt,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.weight(1f),
        )
        if (isStreaming) {
          Spacer(modifier = Modifier.width(8.dp))
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        }
      }
      Text(
        text = responseText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
