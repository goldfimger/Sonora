package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.domain.model.AudioTrack

/**
 * Dedicated Queue sheet opened directly from Now Playing. Holding the drag handle on the right
 * side of any track smoothly drags it up/down to reorder the live playback queue.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingQueueSheet(
  queue: List<AudioTrack>,
  currentTrackId: String?,
  onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onRemoveItem: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(max = 560.dp)
          .padding(horizontal = 16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Antrean Putar",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text =
              if (queue.isEmpty()) "Antrean kosong"
              else "${queue.size} lagu · Tahan tombol di kanan untuk menggeser",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (queue.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Putar lagu dari Songs atau Folders untuk mengisi antrean.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        ReorderableQueueList(
          queue = queue,
          currentTrackId = currentTrackId,
          onPlayTrack = onPlayTrack,
          onMoveItem = onMoveItem,
          onRemoveItem = onRemoveItem,
          contentPadding = PaddingValues(bottom = 28.dp),
        )
      }
    }
  }
}

@Composable
fun ReorderableQueueList(
  queue: List<AudioTrack>,
  currentTrackId: String?,
  onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onRemoveItem: (String) -> Unit,
  contentPadding: PaddingValues = PaddingValues(0.dp),
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  val density = LocalDensity.current
  val rowHeightPx = with(density) { 74.dp.toPx() }

  var draggedTrackId by remember { mutableStateOf<String?>(null) }
  var draggedIndex by remember { mutableIntStateOf(-1) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }

  val currentQueue by rememberUpdatedState(queue)
  val currentOnMove by rememberUpdatedState(onMoveItem)

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxWidth().testTag("reorderable_queue_list"),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    itemsIndexed(queue, key = { _, item -> item.id }) { index, track ->
      val isDragged = draggedTrackId == track.id
      val isActive = track.id == currentTrackId

      Surface(
        shape = RoundedCornerShape(16.dp),
        color =
          when {
            isDragged -> MaterialTheme.colorScheme.surfaceContainerHighest
            isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            else -> MaterialTheme.colorScheme.surfaceContainer
          },
        modifier =
          Modifier.fillMaxWidth()
            .zIndex(if (isDragged) 2f else 0f)
            .graphicsLayer {
              if (isDragged) {
                translationY = dragOffsetY
                scaleX = 1.02f
                scaleY = 1.02f
              }
            }
            .then(
              if (isDragged) Modifier.shadow(6.dp, RoundedCornerShape(16.dp))
              else Modifier
            )
            .clickable { onPlayTrack(track, queue) }
            .testTag("queue_item_${track.title}"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TrackArtworkThumbnail(
            trackId = track.id,
            isActive = isActive,
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(10.dp),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = track.title,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
              color =
                if (isActive) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${track.folderName} · ${track.extension}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          IconButton(
            onClick = { onRemoveItem(track.id) },
            modifier = Modifier.size(40.dp).testTag("queue_remove_${index}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = "Hapus dari antrean",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }

          // Right-side drag handle: hold & slide up/down to reorder live.
          Box(
            modifier =
              Modifier.size(48.dp)
                .background(
                  if (isDragged) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                  else androidx.compose.ui.graphics.Color.Transparent,
                  RoundedCornerShape(12.dp),
                )
                .pointerInput(track.id) {
                  detectDragGestures(
                    onDragStart = {
                      draggedTrackId = track.id
                      draggedIndex = currentQueue.indexOfFirst { it.id == track.id }
                      dragOffsetY = 0f
                    },
                    onDragEnd = {
                      draggedTrackId = null
                      draggedIndex = -1
                      dragOffsetY = 0f
                    },
                    onDragCancel = {
                      draggedTrackId = null
                      draggedIndex = -1
                      dragOffsetY = 0f
                    },
                    onDrag = { change, dragAmount ->
                      change.consume()
                      dragOffsetY += dragAmount.y
                      val curIdx = draggedIndex
                      val list = currentQueue
                      if (curIdx !in list.indices) return@detectDragGestures

                      if (dragOffsetY > rowHeightPx * 0.6f && curIdx < list.lastIndex) {
                        currentOnMove(curIdx, curIdx + 1)
                        draggedIndex = curIdx + 1
                        dragOffsetY -= rowHeightPx
                      } else if (dragOffsetY < -rowHeightPx * 0.6f && curIdx > 0) {
                        currentOnMove(curIdx, curIdx - 1)
                        draggedIndex = curIdx - 1
                        dragOffsetY += rowHeightPx
                      }
                    },
                  )
                }
                .testTag("queue_drag_handle_$index"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.DragHandle,
              contentDescription = "Geser urutan lagu",
              tint =
                if (isDragged) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(24.dp),
            )
          }
        }
      }
    }
  }
}
