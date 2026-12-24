package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AudioTrack

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SonoraTopBar(
  title: String,
  subtitle: String? = null,
  showBack: Boolean = false,
  onBack: () -> Unit = {},
  showHomeActions: Boolean = false,
  onSearchClick: () -> Unit = {},
  onEqualizerClick: () -> Unit = {},
  onAudioLabClick: () -> Unit = {},
  onSettingsClick: () -> Unit = {},
) {
  TopAppBar(
    title = {
      Column {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    },
    navigationIcon = {
      if (showBack) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("top_bar_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.action_back),
          )
        }
      }
    },
    actions = {
      if (showHomeActions) {
        IconButton(
          onClick = onSearchClick,
          modifier = Modifier.testTag("top_bar_search_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = stringResource(R.string.action_open_search),
          )
        }
        IconButton(
          onClick = onEqualizerClick,
          modifier = Modifier.testTag("top_bar_equalizer_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Equalizer,
            contentDescription = stringResource(R.string.action_open_equalizer),
          )
        }
        IconButton(
          onClick = onAudioLabClick,
          modifier = Modifier.testTag("top_bar_audio_lab_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = stringResource(R.string.action_open_audio_lab),
            tint = MaterialTheme.colorScheme.secondary,
          )
        }
        IconButton(
          onClick = onSettingsClick,
          modifier = Modifier.testTag("top_bar_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = stringResource(R.string.action_open_settings),
          )
        }
      }
    },
    colors =
      TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
        titleContentColor = MaterialTheme.colorScheme.onBackground,
      ),
  )
}

@Composable
fun SectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onBackground,
    )
    if (actionLabel != null && onAction != null) {
      Surface(
        onClick = onAction,
        color = Color.Transparent,
        shape = RoundedCornerShape(10.dp),
      ) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
      }
    }
  }
}

@Composable
fun StatusPill(
  text: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = containerColor,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = contentColor,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun MiniPlayerBar(
  currentTrack: AudioTrack?,
  isPlaying: Boolean,
  positionMs: Long,
  durationMs: Long,
  onOpenNowPlaying: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  expandProgressProvider: () -> Float,
  onDragDelta: (Float) -> Unit,
  onDragEnd: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val dragState = rememberDraggableState { delta -> onDragDelta(delta) }
  val trackColor = MaterialTheme.colorScheme.outlineVariant
  val fillColor = MaterialTheme.colorScheme.primary
  val fraction =
    if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 6.dp)
        .graphicsLayer {
          // Deferred read: zero recomposition while dragging/animating Now Playing
          val p = expandProgressProvider()
          alpha = (1f - p * 2.5f).coerceIn(0f, 1f)
          translationY = -p * 24f
        }
        .clip(RoundedCornerShape(18.dp))
        .draggable(
          orientation = Orientation.Vertical,
          state = dragState,
          onDragStopped = { velocity -> onDragEnd(velocity) },
        )
        .clickable(onClick = onOpenNowPlaying)
        .testTag("mini_player_bar"),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = RoundedCornerShape(18.dp),
  ) {
    Column {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(2.dp)
            .drawBehind {
              drawRect(color = trackColor)
              if (fraction > 0f) {
                drawRect(color = fillColor, size = Size(size.width * fraction, size.height))
              }
            }
      )

      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_album_placeholder),
          contentDescription = stringResource(R.string.cd_album_art),
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = currentTrack?.title ?: stringResource(R.string.mini_player_idle_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              if (currentTrack != null) "${currentTrack.folderName} · ${currentTrack.extension}"
              else stringResource(R.string.mini_player_idle_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = {
            if (currentTrack != null) onTogglePlayPause() else onOpenNowPlaying()
          },
          modifier = Modifier.testTag("mini_player_play_button"),
        ) {
          Box(
            modifier =
              Modifier.size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
              contentDescription = stringResource(R.string.cd_play_pause),
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        IconButton(
          onClick = {
            if (currentTrack != null) onSkipNext() else onOpenNowPlaying()
          },
          modifier = Modifier.testTag("mini_player_next_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.SkipNext,
            contentDescription = stringResource(R.string.cd_next),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}
