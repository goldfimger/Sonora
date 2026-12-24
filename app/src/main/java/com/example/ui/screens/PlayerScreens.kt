package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.model.AudioTrack
import com.example.ui.components.ReorderableQueueList

@Composable
fun QueueScreen(
  queue: List<AudioTrack>,
  currentTrackId: String?,
  onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onRemoveItem: (String) -> Unit,
  contentPadding: PaddingValues,
) {
  if (queue.isEmpty()) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
          )
    ) {
      EmptyLibraryStateCard(
        title = "Antrean kosong",
        body = "Putar lagu dari menu Songs atau Folders untuk mengisi antrean.",
      )
    }
  } else {
    ReorderableQueueList(
      queue = queue,
      currentTrackId = currentTrackId,
      onPlayTrack = onPlayTrack,
      onMoveItem = onMoveItem,
      onRemoveItem = onRemoveItem,
      contentPadding =
        PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = 8.dp,
          bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
    )
  }
}
