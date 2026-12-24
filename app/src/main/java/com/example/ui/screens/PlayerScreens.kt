package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.model.AudioTrack

@Composable
fun QueueScreen(
  queue: List<AudioTrack>,
  currentTrackId: String?,
  onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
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
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (queue.isEmpty()) {
      item {
        EmptyLibraryStateCard(
          title = "Antrean kosong",
          body = "Putar lagu dari menu Songs atau Folders untuk mengisi antrean.",
        )
      }
    } else {
      items(queue, key = { it.id }) { track ->
        AudioTrackRowCard(
          track = track,
          isActive = track.id == currentTrackId,
          onClick = { onPlayTrack(track, queue) },
        )
      }
    }
  }
}
