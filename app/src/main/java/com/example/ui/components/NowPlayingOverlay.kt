package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.audio.AudioVisualizerEngine
import com.example.core.audio.VISUALIZER_BAR_COUNT
import com.example.domain.model.AudioTrack
import com.example.ui.LyricsState
import com.example.ui.SLEEP_TIMER_MAX_MINUTES
import com.example.ui.SLEEP_TIMER_MIN_MINUTES
import com.example.ui.navigation.Routes
import kotlin.math.roundToInt

private val SLEEP_TIMER_PRESETS_MINUTES = listOf(15, 30, 45, 60, 90, 120)

@Composable
fun NowPlayingOverlay(
  isMounted: Boolean,
  expandProgressProvider: () -> Float,
  fullHeightPx: Float,
  currentTrack: AudioTrack?,
  artworkUrl: String?,
  queue: List<AudioTrack>,
  isPlaying: Boolean,
  positionMs: Long,
  durationMs: Long,
  shuffleEnabled: Boolean,
  repeatAll: Boolean,
  lyricsState: LyricsState,
  lyricsEnabled: Boolean,
  visualizerEnabled: Boolean,
  visualizerBars: FloatArray,
  hasRealVisualizerFft: Boolean,
  sleepTimerRemainingSeconds: Long?,
  onDragDelta: (Float) -> Unit,
  onDragEnd: (Float) -> Unit,
  onDismiss: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onToggleShuffle: () -> Unit,
  onToggleRepeat: () -> Unit,
  onToggleLyrics: () -> Unit,
  onToggleVisualizer: () -> Unit,
  onStartSleepTimer: (Int) -> Unit,
  onCancelSleepTimer: () -> Unit,
  onPlayQueueTrack: (AudioTrack, List<AudioTrack>) -> Unit,
  onMoveQueueItem: (Int, Int) -> Unit,
  onRemoveQueueItem: (String) -> Unit,
  onNavigateAndMinimize: (String) -> Unit,
) {
  BackHandler(enabled = isMounted, onBack = onDismiss)
  if (!isMounted) return

  var showTimerDialog by remember { mutableStateOf(false) }
  var showQueueSheet by remember { mutableStateOf(false) }
  var isUserSeeking by remember { mutableStateOf(false) }
  var seekSliderValue by remember { mutableFloatStateOf(0f) }
  val scrollState = rememberScrollState()

  val currentProvider by rememberUpdatedState(expandProgressProvider)
  val currentOnDragDelta by rememberUpdatedState(onDragDelta)
  val currentOnDragEnd by rememberUpdatedState(onDragEnd)

  val dragState = rememberDraggableState { delta -> currentOnDragDelta(delta) }

  val sheetNestedScroll = remember(scrollState) {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        val dy = available.y
        val draggingDownAtTop = dy > 0f && scrollState.value == 0
        val sheetPartiallyOpen = currentProvider() < 0.999f
        if (draggingDownAtTop || sheetPartiallyOpen) {
          currentOnDragDelta(dy)
          return Offset(0f, dy)
        }
        return Offset.Zero
      }

      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (source == NestedScrollSource.UserInput && available.y > 0f) {
          currentOnDragDelta(available.y)
          return Offset(0f, available.y)
        }
        return Offset.Zero
      }

      override suspend fun onPreFling(available: Velocity): Velocity {
        if (currentProvider() < 0.999f) {
          currentOnDragEnd(available.y)
          return available
        }
        return Velocity.Zero
      }

      override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (currentProvider() < 0.999f) {
          currentOnDragEnd(available.y)
          return available
        }
        return Velocity.Zero
      }
    }
  }

  val density = LocalDensity.current
  val safeHeightPx = if (fullHeightPx > 1f) fullHeightPx else with(density) { 800.dp.toPx() }
  val sliderProgress =
    if (isUserSeeking) seekSliderValue
    else if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    else 0f

  Box(
    modifier =
      Modifier.fillMaxSize().drawBehind {
        val alpha = currentProvider().coerceIn(0f, 1f) * 0.45f
        if (alpha > 0f) drawRect(Color.Black, alpha = alpha)
      }
  ) {
    Surface(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer {
            val p = currentProvider().coerceIn(0f, 1f)
            translationY = (1f - p) * safeHeightPx
          }
          .nestedScroll(sheetNestedScroll)
          .draggable(
            orientation = Orientation.Vertical,
            state = dragState,
            onDragStopped = { velocity -> currentOnDragEnd(velocity) },
          ),
      color = MaterialTheme.colorScheme.background,
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(40.dp)
              .draggable(
                orientation = Orientation.Vertical,
                state = dragState,
                onDragStopped = { velocity -> currentOnDragEnd(velocity) },
              )
              .clickable(onClick = onDismiss)
              .testTag("now_playing_drag_pill"),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier.width(44.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.outlineVariant)
          )
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
          val minBodyHeight = maxHeight

          Column(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = minBodyHeight)
                .verticalScroll(scrollState)
                .padding(top = 8.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
          ) {
            // Group 1: 3-layer Artwork -> Real Beat-Synced Visualizer -> Synced Lyrics
            Box(
              modifier =
                Modifier.widthIn(max = 380.dp)
                  .fillMaxWidth(0.90f)
                  .aspectRatio(1f)
                  .clip(RoundedCornerShape(28.dp))
                  .testTag("now_playing_artwork_stage"),
              contentAlignment = Alignment.Center,
            ) {
              TrackStageArtwork(
                trackId = currentTrack?.id,
                artworkUrl = artworkUrl,
                contentDescription = stringResource(R.string.cd_album_art),
                modifier = Modifier.fillMaxSize(),
              )

              if (visualizerEnabled) {
                BeatVisualizerOverlay(
                  isPlaying = isPlaying,
                  positionMs = positionMs,
                  fftBars = visualizerBars,
                  hasRealFft = hasRealVisualizerFft,
                  primaryColor = MaterialTheme.colorScheme.primary,
                  secondaryColor = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.fillMaxSize().testTag("now_playing_visualizer_overlay"),
                )
              }

              if (lyricsEnabled && lyricsState.lines.isNotEmpty()) {
                ArtworkLyricsOverlay(
                  lyricsState = lyricsState,
                  modifier = Modifier.fillMaxSize().testTag("now_playing_lyrics_overlay"),
                )
              }
            }

            // Group 2: Song metadata + seek slider
            Column(
              modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = currentTrack?.title ?: stringResource(R.string.mini_player_idle_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      if (currentTrack != null) "${currentTrack.folderName} · ${currentTrack.extension}"
                      else stringResource(R.string.mini_player_idle_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(
                  onClick = { onNavigateAndMinimize(Routes.FAVORITES) },
                  modifier = Modifier.testTag("now_playing_favorite_button"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite),
                  )
                }
              }

              Column(modifier = Modifier.fillMaxWidth()) {
                Slider(
                  value = sliderProgress,
                  onValueChange = {
                    isUserSeeking = true
                    seekSliderValue = it
                  },
                  onValueChangeFinished = {
                    if (durationMs > 0L) {
                      onSeekTo((seekSliderValue * durationMs).toLong())
                    }
                    isUserSeeking = false
                  },
                  enabled = currentTrack != null && durationMs > 0L,
                  modifier = Modifier.fillMaxWidth().testTag("now_playing_seek_slider"),
                )
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  val displayPos =
                    if (isUserSeeking && durationMs > 0L) (seekSliderValue * durationMs).toLong()
                    else positionMs
                  Text(
                    formatTrackDuration(displayPos),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    formatTrackDuration(durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            // Group 3: Main playback controls
            Row(
              modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(
                onClick = onToggleShuffle,
                modifier = Modifier.testTag("now_playing_shuffle_button"),
              ) {
                Icon(
                  Icons.Outlined.Shuffle,
                  contentDescription = stringResource(R.string.cd_shuffle),
                  tint =
                    if (shuffleEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(
                onClick = onSkipPrevious,
                enabled = currentTrack != null,
                modifier = Modifier.testTag("now_playing_prev_button"),
              ) {
                Icon(
                  Icons.Filled.SkipPrevious,
                  contentDescription = stringResource(R.string.cd_previous),
                  modifier = Modifier.size(32.dp),
                )
              }
              FilledIconButton(
                onClick = {
                  if (currentTrack != null) onTogglePlayPause()
                  else onNavigateAndMinimize(Routes.FOLDERS)
                },
                shape = CircleShape,
                colors =
                  IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
                modifier = Modifier.size(68.dp).testTag("now_playing_play_button"),
              ) {
                Icon(
                  imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                  contentDescription = stringResource(R.string.cd_play_pause),
                  modifier = Modifier.size(34.dp),
                )
              }
              IconButton(
                onClick = onSkipNext,
                enabled = currentTrack != null,
                modifier = Modifier.testTag("now_playing_next_button"),
              ) {
                Icon(
                  Icons.Filled.SkipNext,
                  contentDescription = stringResource(R.string.cd_next),
                  modifier = Modifier.size(32.dp),
                )
              }
              IconButton(
                onClick = onToggleRepeat,
                modifier = Modifier.testTag("now_playing_repeat_button"),
              ) {
                Icon(
                  Icons.Outlined.Repeat,
                  contentDescription = stringResource(R.string.cd_repeat),
                  tint =
                    if (repeatAll) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            // Group 4: Utility actions: EQ, Visualizer, Lyrics Toggle, Timer, Dedicated Queue Sheet
            Row(
              modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.Top,
            ) {
              NowPlayingActionButton(
                icon = Icons.Outlined.Equalizer,
                label = "EQ",
                active = false,
                onClick = { onNavigateAndMinimize(Routes.EQUALIZER) },
                testTag = "now_playing_equalizer_button",
              )
              NowPlayingActionButton(
                icon = Icons.Outlined.GraphicEq,
                label = "Visual",
                active = visualizerEnabled,
                onClick = onToggleVisualizer,
                testTag = "now_playing_visualizer_toggle",
              )
              NowPlayingActionButton(
                icon = Icons.Outlined.Lyrics,
                label = "Lyrics",
                active = lyricsEnabled,
                onClick = onToggleLyrics,
                testTag = "now_playing_lyrics_toggle",
              )
              NowPlayingActionButton(
                icon = Icons.Outlined.Timer,
                label =
                  if (sleepTimerRemainingSeconds != null) {
                    formatCountdown(sleepTimerRemainingSeconds)
                  } else {
                    "Timer"
                  },
                active = sleepTimerRemainingSeconds != null,
                onClick = { showTimerDialog = true },
                testTag = "now_playing_timer_button",
              )
              NowPlayingActionButton(
                icon = Icons.AutoMirrored.Outlined.QueueMusic,
                label = "Queue",
                active = showQueueSheet,
                onClick = { showQueueSheet = true },
                testTag = "now_playing_queue_button",
              )
            }
          }
        }
      }
    }
  }

  if (showQueueSheet) {
    NowPlayingQueueSheet(
      queue = queue,
      currentTrackId = currentTrack?.id,
      onPlayTrack = onPlayQueueTrack,
      onMoveItem = onMoveQueueItem,
      onRemoveItem = onRemoveQueueItem,
      onDismiss = { showQueueSheet = false },
    )
  }

  if (showTimerDialog) {
    SleepTimerDialog(
      remainingSeconds = sleepTimerRemainingSeconds,
      onDismiss = { showTimerDialog = false },
      onStartTimer = { minutes ->
        onStartSleepTimer(minutes)
        showTimerDialog = false
      },
      onCancelTimer = {
        onCancelSleepTimer()
        showTimerDialog = false
      },
    )
  }
}

@Composable
private fun BeatVisualizerOverlay(
  isPlaying: Boolean,
  positionMs: Long,
  fftBars: FloatArray,
  hasRealFft: Boolean,
  primaryColor: Color,
  secondaryColor: Color,
  modifier: Modifier = Modifier,
) {
  if (!isPlaying) {
    // Completely flat, motionless standby line while paused or idle
    Canvas(modifier = modifier) {
      val barCount = VISUALIZER_BAR_COUNT
      val baselineY = size.height * 0.88f
      val horizontalPad = size.width * 0.08f
      val usableWidth = size.width - horizontalPad * 2f
      val step = usableWidth / barCount
      val barWidth = (step * 0.50f).coerceAtLeast(3f)
      val flatHeight = 3.dp.toPx()

      for (i in 0 until barCount) {
        val x = horizontalPad + i * step + (step - barWidth) / 2f
        val top = baselineY - flatHeight / 2f
        drawRoundRect(
          color = primaryColor.copy(alpha = 0.34f),
          topLeft = Offset(x, top),
          size = Size(barWidth, flatHeight),
          cornerRadius = CornerRadius(flatHeight / 2f, flatHeight / 2f),
        )
      }
    }
    return
  }

  // Smooth 60fps physics state mimicking AOSP / LineageOS Pulse visualizer.
  val displayedBars = remember { FloatArray(VISUALIZER_BAR_COUNT) { 0.04f } }
  val latestFft by rememberUpdatedState(fftBars)
  val latestHasRealFft by rememberUpdatedState(hasRealFft)
  var frameTick by remember { mutableLongStateOf(0L) }

  LaunchedEffect(Unit) {
    var startNanos = -1L
    while (true) {
      withFrameNanos { nanos ->
        if (startNanos < 0L) startNanos = nanos
        val elapsedSec = (nanos - startNanos) / 1_000_000_000.0
        val targets =
          if (latestHasRealFft && latestFft.size == VISUALIZER_BAR_COUNT) {
            latestFft
          } else {
            AudioVisualizerEngine.computeSmoothBeatWave(elapsedSec, VISUALIZER_BAR_COUNT)
          }

        // Fast attack on drum beats, silky gravity falloff like AOSP Pulse.
        for (i in 0 until VISUALIZER_BAR_COUNT) {
          val target = targets[i].coerceIn(0.03f, 1f)
          val cur = displayedBars[i]
          displayedBars[i] =
            if (target > cur) cur + (target - cur) * 0.44f
            else cur + (target - cur) * 0.11f
        }
        frameTick = nanos
      }
    }
  }

  Canvas(modifier = modifier) {
    // Reading frameTick triggers smooth per-frame draw without recomposing parent screens.
    @Suppress("UNUSED_VARIABLE")
    val tick = frameTick

    val barCount = VISUALIZER_BAR_COUNT
    val baselineY = size.height * 0.88f
    val maxWaveHeight = size.height * 0.36f
    val horizontalPad = size.width * 0.08f
    val usableWidth = size.width - horizontalPad * 2f
    val step = usableWidth / barCount
    val barWidth = (step * 0.50f).coerceAtLeast(3f)

    // Layer 1: Smooth translucent AOSP wave ribbon following beat peaks.
    val wavePath = Path()
    wavePath.moveTo(horizontalPad, baselineY)
    for (i in 0 until barCount) {
      val cx = horizontalPad + i * step + step / 2f
      val h = (maxWaveHeight * displayedBars[i]).coerceAtLeast(2f)
      val py = baselineY - h
      if (i == 0) {
        wavePath.lineTo(cx, py)
      } else {
        val prevCx = horizontalPad + (i - 1) * step + step / 2f
        val prevH = (maxWaveHeight * displayedBars[i - 1]).coerceAtLeast(2f)
        val prevPy = baselineY - prevH
        val midX = (prevCx + cx) / 2f
        wavePath.cubicTo(midX, prevPy, midX, py, cx, py)
      }
    }
    wavePath.lineTo(horizontalPad + usableWidth, baselineY)
    wavePath.close()

    drawPath(
      path = wavePath,
      brush =
        Brush.verticalGradient(
          colors =
            listOf(
              secondaryColor.copy(alpha = 0.36f),
              primaryColor.copy(alpha = 0.16f),
              Color.Transparent,
            ),
          startY = baselineY - maxWaveHeight,
          endY = baselineY,
        ),
    )

    // Layer 2: Crisp mirrored rounded capsule bars pulsing above the baseline.
    for (i in 0 until barCount) {
      val level = displayedBars[i].coerceIn(0.03f, 1f)
      val barHeight = (maxWaveHeight * level).coerceAtLeast(3.dp.toPx())
      val x = horizontalPad + i * step + (step - barWidth) / 2f
      val top = baselineY - barHeight

      val isCenter = i in (barCount / 2 - 3)..(barCount / 2 + 2)
      val color =
        if (isCenter) secondaryColor.copy(alpha = 0.86f)
        else primaryColor.copy(alpha = 0.78f)

      drawRoundRect(
        color = color,
        topLeft = Offset(x, top),
        size = Size(barWidth, barHeight),
        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
      )
    }
  }
}

@Composable
private fun ArtworkLyricsOverlay(
  lyricsState: LyricsState,
  modifier: Modifier = Modifier,
) {
  if (lyricsState.lines.isEmpty()) return

  Box(
    modifier =
      modifier.background(
        Brush.verticalGradient(
          colors =
            listOf(
              Color.Black.copy(alpha = 0.52f),
              Color.Black.copy(alpha = 0.34f),
              Color.Black.copy(alpha = 0.64f),
            )
        )
      ),
    contentAlignment = Alignment.Center,
  ) {
    val listState = rememberLazyListState()
    val activeIndex = lyricsState.activeLineIndex

    LaunchedEffect(activeIndex) {
      if (activeIndex >= 0 && activeIndex < lyricsState.lines.size) {
        listState.animateScrollToItem(index = activeIndex)
      }
    }

    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 96.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      itemsIndexed(lyricsState.lines) { index, line ->
        val isActive = index == activeIndex
        Text(
          text = line.text,
          color =
            if (isActive) MaterialTheme.colorScheme.primary
            else Color.White.copy(alpha = if (index < activeIndex) 0.52f else 0.72f),
          fontSize = if (isActive) 19.sp else 14.sp,
          fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
          lineHeight = if (isActive) 26.sp else 20.sp,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
private fun NowPlayingActionButton(
  icon: ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      Modifier.widthIn(min = 58.dp)
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 6.dp, vertical = 6.dp)
        .testTag(testTag),
  ) {
    Box(
      modifier =
        Modifier.size(40.dp)
          .clip(CircleShape)
          .background(
            if (active) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh
          ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint =
          if (active) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
    }
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color =
        if (active) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun SleepTimerDialog(
  remainingSeconds: Long?,
  onDismiss: () -> Unit,
  onStartTimer: (Int) -> Unit,
  onCancelTimer: () -> Unit,
) {
  var selectedMinutes by remember { mutableIntStateOf(30) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Sleep Timer") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text =
            if (remainingSeconds != null) {
              "Timer aktif: ${formatCountdown(remainingSeconds)} tersisa."
            } else {
              "Hentikan pemutaran otomatis (15 menit – 2 jam)."
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SLEEP_TIMER_PRESETS_MINUTES.forEach { minutes ->
            val label =
              if (minutes >= 60) {
                "${minutes / 60}j${if (minutes % 60 > 0) " ${minutes % 60}m" else ""}"
              } else {
                "${minutes}m"
              }
            FilterChip(
              selected = selectedMinutes == minutes,
              onClick = { selectedMinutes = minutes },
              label = { Text(label) },
              modifier = Modifier.testTag("sleep_timer_preset_$minutes"),
            )
          }
        }

        Column {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("Durasi", style = MaterialTheme.typography.labelMedium)
            Text(
              text = formatMinutesLabel(selectedMinutes),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
            )
          }
          Slider(
            value = selectedMinutes.toFloat(),
            onValueChange = {
              selectedMinutes =
                it.roundToInt().coerceIn(SLEEP_TIMER_MIN_MINUTES, SLEEP_TIMER_MAX_MINUTES)
            },
            valueRange = SLEEP_TIMER_MIN_MINUTES.toFloat()..SLEEP_TIMER_MAX_MINUTES.toFloat(),
            steps = ((SLEEP_TIMER_MAX_MINUTES - SLEEP_TIMER_MIN_MINUTES) / 5) - 1,
            modifier = Modifier.fillMaxWidth().testTag("sleep_timer_slider"),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onStartTimer(selectedMinutes) },
        modifier = Modifier.testTag("sleep_timer_start_button"),
      ) {
        Text("Mulai")
      }
    },
    dismissButton = {
      Row {
        if (remainingSeconds != null) {
          TextButton(
            onClick = onCancelTimer,
            modifier = Modifier.testTag("sleep_timer_cancel_button"),
          ) {
            Text("Matikan")
          }
        }
        TextButton(onClick = onDismiss) { Text("Batal") }
      }
    },
  )
}

fun formatCountdown(totalSeconds: Long): String {
  val safe = totalSeconds.coerceAtLeast(0L)
  val hours = safe / 3600L
  val minutes = (safe % 3600L) / 60L
  val seconds = safe % 60L
  return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds)
  else "%02d:%02d".format(minutes, seconds)
}

fun formatTrackDuration(durationMs: Long): String {
  if (durationMs <= 0L) return "00:00"
  return formatCountdown(durationMs / 1000L)
}

private fun formatMinutesLabel(minutes: Int): String {
  val h = minutes / 60
  val m = minutes % 60
  return when {
    h > 0 && m > 0 -> "$h jam $m menit"
    h > 0 -> "$h jam"
    else -> "$m menit"
  }
}
