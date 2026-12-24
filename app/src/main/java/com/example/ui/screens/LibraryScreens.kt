package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.audio.TrackArtworkCache
import com.example.core.audio.TrackTechnicalInfo
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.domain.model.AudioFolder
import com.example.domain.model.AudioSortOrder
import com.example.domain.model.AudioTrack
import com.example.ui.components.TrackArtworkThumbnail
import com.example.ui.components.formatTrackDuration
import java.util.Locale

private fun sortTracks(tracks: List<AudioTrack>, sortOrder: AudioSortOrder): List<AudioTrack> =
  when (sortOrder) {
    AudioSortOrder.TITLE_ASC -> tracks.sortedBy { it.title.lowercase(Locale.ROOT) }
    AudioSortOrder.TITLE_DESC -> tracks.sortedByDescending { it.title.lowercase(Locale.ROOT) }
    AudioSortOrder.ARTIST_ASC -> tracks.sortedBy { it.artist.lowercase(Locale.ROOT) }
    AudioSortOrder.ALBUM_ASC -> tracks.sortedBy { it.album.lowercase(Locale.ROOT) }
    AudioSortOrder.DATE_ADDED_DESC -> tracks.reversed()
    AudioSortOrder.DURATION_DESC -> tracks.sortedByDescending { it.durationMs }
  }

private fun formatFileSize(sizeBytes: Long): String {
  if (sizeBytes <= 0L) return ""
  val mb = sizeBytes / (1024.0 * 1024.0)
  return if (mb >= 1.0) "%.1f MB".format(mb) else "${sizeBytes / 1024L} KB"
}

data class TrackRowActions(
  val playlists: List<PlaylistEntity> = emptyList(),
  val onAddToPlaylist: (PlaylistEntity, AudioTrack) -> Unit = { _, _ -> },
  val onCreatePlaylistAndAdd: (String, AudioTrack) -> Unit = { _, _ -> },
  val onAddToQueue: (AudioTrack) -> Unit = {},
  val onDeleteTrack: (AudioTrack) -> Unit = {},
)

@Composable
fun SongsScreen(
  tracks: List<AudioTrack>,
  folderCount: Int,
  hasAllFilesAccess: Boolean,
  currentTrackId: String?,
  isScanning: Boolean,
  scanMessage: String?,
  sortOrder: AudioSortOrder,
  trackActions: TrackRowActions,
  onSelectSort: (AudioSortOrder) -> Unit,
  onRequestAllFilesAccess: () -> Unit,
  onRescan: () -> Unit,
  onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
  contentPadding: PaddingValues,
) {
  val sortedTracks = remember(tracks, sortOrder) { sortTracks(tracks, sortOrder) }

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
    item {
      AllFilesAccessCard(
        hasAllFilesAccess = hasAllFilesAccess,
        audioFolderCount = folderCount,
        trackCount = tracks.size,
        isScanning = isScanning,
        message = scanMessage,
        onRequestAllFilesAccess = onRequestAllFilesAccess,
        onRescan = onRescan,
      )
    }

    if (sortedTracks.isNotEmpty()) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AudioSortOrder.entries.forEach { order ->
            FilterChip(
              selected = sortOrder == order,
              onClick = { onSelectSort(order) },
              label = { Text(order.label) },
              modifier = Modifier.testTag("sort_chip_${order.name.lowercase()}"),
            )
          }
        }
      }

      items(sortedTracks, key = { it.id }) { track ->
        AudioTrackRowCard(
          track = track,
          isActive = track.id == currentTrackId,
          actions = trackActions,
          onClick = { onPlayTrack(track, sortedTracks) },
        )
      }
    } else if (!isScanning) {
      item {
        EmptyLibraryStateCard(
          title = if (hasAllFilesAccess) "Tidak ada file audio" else "Izin akses file diperlukan",
          body =
            if (hasAllFilesAccess) "Letakkan file musik di penyimpanan internal atau kartu SD lalu pindai ulang."
            else "Aktifkan Akses Semua File agar Sonora otomatis menampilkan semua folder berisi audio.",
        )
      }
    }
  }
}

@Composable
fun FoldersScreen(
  folders: List<AudioFolder>,
  hasAllFilesAccess: Boolean,
  currentTrackId: String?,
  isScanning: Boolean,
  scanMessage: String?,
  trackActions: TrackRowActions,
  onRequestAllFilesAccess: () -> Unit,
  onRescan: () -> Unit,
  onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
  contentPadding: PaddingValues,
) {
  var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
  val selectedFolder = remember(folders, selectedFolderId) {
    folders.firstOrNull { it.id == selectedFolderId }
  }

  BackHandler(enabled = selectedFolder != null) { selectedFolderId = null }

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
    if (selectedFolder == null) {
      item {
        AllFilesAccessCard(
          hasAllFilesAccess = hasAllFilesAccess,
          audioFolderCount = folders.size,
          trackCount = folders.sumOf { it.trackCount },
          isScanning = isScanning,
          message = scanMessage,
          onRequestAllFilesAccess = onRequestAllFilesAccess,
          onRescan = onRescan,
        )
      }

      if (folders.isEmpty() && !isScanning) {
        item {
          EmptyLibraryStateCard(
            title = if (hasAllFilesAccess) "Belum ada folder audio" else "Izin akses file diperlukan",
            body =
              if (hasAllFilesAccess) "Hanya folder yang berisi file audio yang ditampilkan di sini."
              else "Aktifkan Akses Semua File untuk memindai folder audio otomatis di memori internal dan kartu SD.",
          )
        }
      } else {
        items(folders, key = { it.id }) { folder ->
          AudioFolderCard(
            folder = folder,
            onOpen = { selectedFolderId = folder.id },
          )
        }
      }
    } else {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = { selectedFolderId = null },
              modifier = Modifier.testTag("folder_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = selectedFolder.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${selectedFolder.trackCount} lagu · ${selectedFolder.relativePath}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      items(selectedFolder.tracks, key = { it.id }) { track ->
        AudioTrackRowCard(
          track = track,
          isActive = track.id == currentTrackId,
          actions = trackActions,
          onClick = { onPlayTrack(track, selectedFolder.tracks) },
        )
      }
    }
  }
}

@Composable
fun LibraryCategoryScreen(
  categoryTitle: String,
  categorySubtitle: String,
  tracks: List<AudioTrack>,
  hasAllFilesAccess: Boolean,
  currentTrackId: String?,
  sortOrder: AudioSortOrder,
  trackActions: TrackRowActions = TrackRowActions(),
  onSelectSort: (AudioSortOrder) -> Unit,
  onRequestAllFilesAccess: () -> Unit,
  onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
  contentPadding: PaddingValues,
) {
  val sortedTracks = remember(tracks, sortOrder) { sortTracks(tracks, sortOrder) }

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
    if (!hasAllFilesAccess) {
      item {
        AllFilesAccessCard(
          hasAllFilesAccess = false,
          audioFolderCount = 0,
          trackCount = 0,
          isScanning = false,
          message = null,
          onRequestAllFilesAccess = onRequestAllFilesAccess,
          onRescan = {},
        )
      }
    }

    if (sortedTracks.isEmpty()) {
      item {
        EmptyLibraryStateCard(title = "Belum ada $categoryTitle", body = categorySubtitle)
      }
    } else {
      item {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AudioSortOrder.entries.forEach { order ->
            FilterChip(
              selected = sortOrder == order,
              onClick = { onSelectSort(order) },
              label = { Text(order.label) },
              modifier = Modifier.testTag("sort_chip_${order.name.lowercase()}"),
            )
          }
        }
      }
      items(sortedTracks, key = { it.id }) { track ->
        AudioTrackRowCard(
          track = track,
          isActive = track.id == currentTrackId,
          actions = trackActions,
          onClick = { onPlayTrack(track, sortedTracks) },
        )
      }
    }
  }
}

@Composable
private fun AllFilesAccessCard(
  hasAllFilesAccess: Boolean,
  audioFolderCount: Int,
  trackCount: Int,
  isScanning: Boolean,
  message: String?,
  onRequestAllFilesAccess: () -> Unit,
  onRescan: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (hasAllFilesAccess) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
          else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
      ),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (hasAllFilesAccess) "Akses Semua File Aktif" else "Izin Akses Semua File",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text =
              if (isScanning) "Memindai folder audio…"
              else if (trackCount > 0) "$audioFolderCount folder audio · $trackCount lagu"
              else message ?: "Hanya menampilkan folder yang berisi file audio.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (isScanning) {
          CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
        }
      }

      if (!hasAllFilesAccess) {
        Button(
          onClick = onRequestAllFilesAccess,
          modifier = Modifier.testTag("grant_all_files_access_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Shield,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Izinkan Akses File")
        }
      } else {
        OutlinedButton(
          onClick = onRescan,
          enabled = !isScanning,
          modifier = Modifier.testTag("rescan_library_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Pindai Ulang")
        }
      }
    }
  }
}

@Composable
private fun AudioFolderCard(
  folder: AudioFolder,
  onOpen: () -> Unit,
) {
  Card(
    onClick = onOpen,
    modifier = Modifier.fillMaxWidth().testTag("audio_folder_card_${folder.name}"),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Outlined.Folder,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(26.dp),
        )
      }
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = folder.name,
          style = MaterialTheme.typography.titleMedium,
          fontSize = 16.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "${folder.trackCount} lagu · ${folder.relativePath}",
          style = MaterialTheme.typography.bodySmall,
          fontSize = 13.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun AudioTrackRowCard(
  track: AudioTrack,
  isActive: Boolean,
  actions: TrackRowActions? = null,
  onClick: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }
  var showPlaylistDialog by remember { mutableStateOf(false) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  var showInfoDialog by remember { mutableStateOf(false) }

  Card(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().testTag("track_row_${track.title}"),
    shape = RoundedCornerShape(16.dp),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
          else MaterialTheme.colorScheme.surfaceContainer
      ),
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth().padding(start = 14.dp, end = if (actions != null) 4.dp else 14.dp, top = 12.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TrackArtworkThumbnail(
        trackId = track.id,
        isActive = isActive,
        modifier = Modifier.size(48.dp),
        shape = RoundedCornerShape(12.dp),
      )
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.titleMedium,
          fontSize = 15.5.sp,
          fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
          color =
            if (isActive) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        val metaParts = buildList {
          add(track.folderName)
          add(track.extension)
          val sizeLabel = formatFileSize(track.sizeBytes)
          if (sizeLabel.isNotEmpty()) add(sizeLabel)
        }
        Text(
          text = metaParts.joinToString(" · "),
          style = MaterialTheme.typography.bodySmall,
          fontSize = 12.5.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (track.lrcUri != null) {
        Icon(
          imageVector = Icons.Outlined.Lyrics,
          contentDescription = "LRC",
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.padding(horizontal = 4.dp).size(18.dp),
        )
      }
      if (actions != null) {
        Box {
          IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.testTag("track_menu_${track.title}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.MoreVert,
              contentDescription = "Opsi lagu",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
          ) {
            DropdownMenuItem(
              text = { Text("Tambah ke playlist") },
              leadingIcon = { Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, contentDescription = null) },
              onClick = {
                menuExpanded = false
                showPlaylistDialog = true
              },
            )
            DropdownMenuItem(
              text = { Text("Tambah ke antrean") },
              leadingIcon = { Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = null) },
              onClick = {
                menuExpanded = false
                actions.onAddToQueue(track)
              },
            )
            DropdownMenuItem(
              text = { Text("Info file") },
              leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
              onClick = {
                menuExpanded = false
                showInfoDialog = true
              },
            )
            HorizontalDivider()
            DropdownMenuItem(
              text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
              leadingIcon = {
                Icon(
                  Icons.Outlined.DeleteOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                )
              },
              onClick = {
                menuExpanded = false
                showDeleteDialog = true
              },
            )
          }
        }
      }
    }
  }

  if (showPlaylistDialog && actions != null) {
    AddToPlaylistDialog(
      track = track,
      playlists = actions.playlists,
      onDismiss = { showPlaylistDialog = false },
      onSelectPlaylist = { playlist ->
        actions.onAddToPlaylist(playlist, track)
        showPlaylistDialog = false
      },
      onCreateAndAdd = { name ->
        actions.onCreatePlaylistAndAdd(name, track)
        showPlaylistDialog = false
      },
    )
  }

  if (showDeleteDialog && actions != null) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text("Hapus file audio?") },
      text = {
        Text(
          "\"${track.title}\" akan dihapus permanen dari penyimpanan perangkat.",
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            actions.onDeleteTrack(track)
            showDeleteDialog = false
          },
          colors =
            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("Hapus")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) { Text("Batal") }
      },
    )
  }

  if (showInfoDialog) {
    TrackInfoDialog(track = track, onDismiss = { showInfoDialog = false })
  }
}

@Composable
private fun AddToPlaylistDialog(
  track: AudioTrack,
  playlists: List<PlaylistEntity>,
  onDismiss: () -> Unit,
  onSelectPlaylist: (PlaylistEntity) -> Unit,
  onCreateAndAdd: (String) -> Unit,
) {
  var newName by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Tambah ke playlist") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (playlists.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            playlists.forEach { playlist ->
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectPlaylist(playlist) }
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Outlined.LibraryMusic,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = playlist.name,
                  style = MaterialTheme.typography.bodyMedium,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${playlist.trackCount}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
        OutlinedTextField(
          value = newName,
          onValueChange = { newName = it },
          label = { Text("Atau buat playlist baru") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      if (newName.isNotBlank()) {
        Button(onClick = { onCreateAndAdd(newName) }) {
          Text("Buat & Tambah")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Tutup") }
    },
  )
}

@Composable
private fun TrackInfoDialog(track: AudioTrack, onDismiss: () -> Unit) {
  var techInfo by remember(track.id) { mutableStateOf<TrackTechnicalInfo?>(null) }

  LaunchedEffect(track.id) {
    techInfo = TrackArtworkCache.loadTechnicalInfo(track.id)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Info File") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        InfoRow("Judul", track.title)
        InfoRow("Folder", track.folderName)
        InfoRow("Format", track.extension)
        val sizeStr = formatFileSize(track.sizeBytes)
        if (sizeStr.isNotEmpty()) InfoRow("Ukuran", sizeStr)
        val info = techInfo
        if (info != null) {
          if (info.durationMs > 0L) InfoRow("Durasi", formatTrackDuration(info.durationMs))
          if (!info.artist.isNullOrBlank()) InfoRow("Artis", info.artist)
          if (!info.album.isNullOrBlank()) InfoRow("Album", info.album)
          if (info.bitrateKbps > 0) InfoRow("Bitrate", "${info.bitrateKbps} kbps")
          if (info.sampleRateHz > 0) InfoRow("Sample rate", "${info.sampleRateHz} Hz")
          if (!info.mimeType.isNullOrBlank()) InfoRow("MIME", info.mimeType)
        }
        InfoRow("Lirik LRC", if (track.lrcUri != null) "Tersedia otomatis" else "Tidak ada")
        InfoRow("Lokasi", track.id)
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Tutup") }
    },
  )
}

@Composable
private fun InfoRow(label: String, value: String) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
fun PlaylistsScreen(
  playlists: List<PlaylistEntity>,
  allPlaylistTracks: List<PlaylistTrackEntity>,
  currentTrackId: String?,
  trackActions: TrackRowActions,
  onCreatePlaylist: (String, String) -> Unit,
  onDeletePlaylist: (Long) -> Unit,
  onRemoveTrackFromPlaylist: (Long, String) -> Unit,
  onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
  contentPadding: PaddingValues,
) {
  var showCreateDialog by remember { mutableStateOf(false) }
  var selectedPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }

  val selectedPlaylist = remember(playlists, selectedPlaylistId) {
    playlists.firstOrNull { it.id == selectedPlaylistId }
  }
  val playlistTracks =
    remember(allPlaylistTracks, selectedPlaylistId) {
      if (selectedPlaylistId == null) emptyList()
      else
        allPlaylistTracks
          .filter { it.playlistId == selectedPlaylistId }
          .map {
            AudioTrack(
              id = it.trackId,
              title = it.title,
              artist = it.artist,
              album = it.folderName,
              durationMs = 0L,
              sizeBytes = it.sizeBytes,
              folderId = it.folderName,
              folderName = it.folderName,
              extension = it.extension,
              mimeType = "audio/*",
              contentUri = it.contentUri,
              lrcUri = it.lrcUri,
            )
          }
    }

  BackHandler(enabled = selectedPlaylist != null) { selectedPlaylistId = null }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = contentPadding.calculateBottomPadding() + 16.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (selectedPlaylist == null) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Playlists",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Tersimpan lokal di perangkat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Button(
              onClick = { showCreateDialog = true },
              modifier = Modifier.testTag("create_playlist_button"),
            ) {
              Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.action_create_playlist))
            }
          }
        }
      }

      if (playlists.isEmpty()) {
        item {
          EmptyLibraryStateCard(
            title = "Belum ada playlist",
            body = "Ketuk New Playlist atau menu titik tiga pada lagu untuk menambahkan ke playlist.",
          )
        }
      } else {
        items(playlists, key = { it.id }) { playlist ->
          Card(
            onClick = { selectedPlaylistId = playlist.id },
            modifier = Modifier.fillMaxWidth().testTag("playlist_card_${playlist.id}"),
            shape = RoundedCornerShape(18.dp),
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Outlined.LibraryMusic,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(24.dp),
                )
              }
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = playlist.name,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    if (playlist.description.isNotBlank()) "${playlist.trackCount} lagu · ${playlist.description}"
                    else "${playlist.trackCount} lagu",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(
                onClick = { onDeletePlaylist(playlist.id) },
                modifier = Modifier.testTag("delete_playlist_${playlist.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.DeleteOutline,
                  contentDescription = stringResource(R.string.action_delete),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    } else {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(onClick = { selectedPlaylistId = null }) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = selectedPlaylist.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "${playlistTracks.size} lagu",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      if (playlistTracks.isEmpty()) {
        item {
          EmptyLibraryStateCard(
            title = "Playlist masih kosong",
            body = "Gunakan tombol titik tiga pada lagu lalu pilih Tambah ke playlist.",
          )
        }
      } else {
        items(playlistTracks, key = { it.id }) { track ->
          AudioTrackRowCard(
            track = track,
            isActive = track.id == currentTrackId,
            actions =
              trackActions.copy(
                onDeleteTrack = { onRemoveTrackFromPlaylist(selectedPlaylist.id, track.id) }
              ),
            onClick = { onPlayTrack(track, playlistTracks) },
          )
        }
      }
    }
  }

  if (showCreateDialog) {
    CreatePlaylistDialog(
      onDismiss = { showCreateDialog = false },
      onConfirm = { name, desc ->
        onCreatePlaylist(name, desc)
        showCreateDialog = false
      },
    )
  }
}

@Composable
private fun CreatePlaylistDialog(onDismiss: () -> Unit, onConfirm: (String, String) -> Unit) {
  var name by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.playlist_dialog_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(stringResource(R.string.playlist_dialog_hint)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("playlist_name_input"),
        )
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Description (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("playlist_description_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(name, description) },
        enabled = name.isNotBlank(),
        modifier = Modifier.testTag("playlist_save_button"),
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}

@Composable
fun SearchScreen(
  query: String,
  onQueryChange: (String) -> Unit,
  tracks: List<AudioTrack>,
  currentTrackId: String?,
  playlists: List<PlaylistEntity>,
  trackActions: TrackRowActions,
  onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
  onOpenPlaylists: () -> Unit,
  contentPadding: PaddingValues,
) {
  val filteredTracks =
    remember(query, tracks) {
      if (query.isBlank()) emptyList()
      else
        tracks.filter {
          it.title.contains(query, ignoreCase = true) ||
            it.folderName.contains(query, ignoreCase = true) ||
            it.extension.contains(query, ignoreCase = true)
        }
    }

  val filteredPlaylists =
    remember(query, playlists) {
      if (query.isBlank()) playlists
      else
        playlists.filter {
          it.name.contains(query, ignoreCase = true) ||
            it.description.contains(query, ignoreCase = true)
        }
    }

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
    item {
      OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        placeholder = { Text("Cari lagu, folder, atau playlist…") },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("library_search_input"),
      )
    }

    if (filteredTracks.isNotEmpty()) {
      item {
        Text(
          text = "Lagu (${filteredTracks.size})",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      items(filteredTracks, key = { it.id }) { track ->
        AudioTrackRowCard(
          track = track,
          isActive = track.id == currentTrackId,
          actions = trackActions,
          onClick = { onPlayTrack(track, filteredTracks) },
        )
      }
    }

    if (filteredPlaylists.isNotEmpty()) {
      item {
        Text(
          text = "Playlist",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      items(filteredPlaylists, key = { it.id }) { playlist ->
        Card(
          onClick = onOpenPlaylists,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Outlined.LibraryMusic,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(playlist.name, style = MaterialTheme.typography.titleSmall)
          }
        }
      }
    } else if (filteredTracks.isEmpty()) {
      item {
        EmptyLibraryStateCard(
          title = if (query.isBlank()) "Siap mencari koleksi musik" else "Tidak ditemukan",
          body = "Ketik judul lagu, nama folder, atau nama playlist.",
        )
      }
    }
  }
}

@Composable
fun EmptyLibraryStateCard(title: String, body: String) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_empty_library),
        contentDescription = stringResource(R.string.cd_empty_library),
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(120.dp).clip(RoundedCornerShape(20.dp)),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(2.dp))
    }
  }
}
