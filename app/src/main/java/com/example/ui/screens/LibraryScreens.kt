package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.R
import com.example.data.local.PlaylistEntity
import com.example.domain.model.AudioFolder
import com.example.domain.model.AudioSortOrder
import com.example.domain.model.AudioTrack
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

@Composable
fun SongsScreen(
  tracks: List<AudioTrack>,
  folderCount: Int,
  savedTreeUris: Set<String>,
  currentTrackId: String?,
  isScanning: Boolean,
  scanMessage: String?,
  sortOrder: AudioSortOrder,
  onSelectSort: (AudioSortOrder) -> Unit,
  onPickSafFolder: () -> Unit,
  onRescanFolders: () -> Unit,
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
      SafFolderControlCard(
        audioFolderCount = folderCount,
        trackCount = tracks.size,
        hasSavedRoots = savedTreeUris.isNotEmpty(),
        isScanning = isScanning,
        message = scanMessage,
        onPickSafFolder = onPickSafFolder,
        onRescanFolders = onRescanFolders,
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
          onClick = { onPlayTrack(track, sortedTracks) },
        )
      }
    } else if (!isScanning) {
      item {
        EmptyLibraryStateCard(
          title = "Belum ada lagu",
          body = "Pilih folder musik melalui SAF agar semua file audio dan lirik .lrc terbaca otomatis.",
        )
      }
    }
  }
}

@Composable
fun FoldersScreen(
  folders: List<AudioFolder>,
  savedTreeUris: Set<String>,
  currentTrackId: String?,
  isScanning: Boolean,
  scanMessage: String?,
  onPickSafFolder: () -> Unit,
  onRescanFolders: () -> Unit,
  onRemoveSafRoot: (String) -> Unit,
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
        SafFolderControlCard(
          audioFolderCount = folders.size,
          trackCount = folders.sumOf { it.trackCount },
          hasSavedRoots = savedTreeUris.isNotEmpty(),
          isScanning = isScanning,
          message = scanMessage,
          onPickSafFolder = onPickSafFolder,
          onRescanFolders = onRescanFolders,
        )
      }

      if (folders.isEmpty() && !isScanning) {
        item {
          EmptyLibraryStateCard(
            title = "Belum ada folder audio",
            body = "Tekan Pilih Folder untuk membuka penyimpanan internal atau kartu SD melalui SAF.",
          )
        }
      } else {
        items(folders, key = { it.id }) { folder ->
          AudioFolderCard(
            folder = folder,
            canRemoveRoot = folder.treeUri in savedTreeUris && folders.count { it.treeUri == folder.treeUri } == 1,
            onOpen = { selectedFolderId = folder.id },
            onRemoveRoot = { onRemoveSafRoot(folder.treeUri) },
          )
        }
      }
    } else {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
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
                style = MaterialTheme.typography.labelSmall,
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
  currentTrackId: String?,
  sortOrder: AudioSortOrder,
  onSelectSort: (AudioSortOrder) -> Unit,
  onPickSafFolder: () -> Unit,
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
    if (sortedTracks.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            ),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "Pilih folder musik (SAF)",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = categorySubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
              onClick = onPickSafFolder,
              modifier = Modifier.testTag("grant_audio_permission_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.CreateNewFolder,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Pilih Folder")
            }
          }
        }
      }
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
          onClick = { onPlayTrack(track, sortedTracks) },
        )
      }
    }
  }
}

@Composable
private fun SafFolderControlCard(
  audioFolderCount: Int,
  trackCount: Int,
  hasSavedRoots: Boolean,
  isScanning: Boolean,
  message: String?,
  onPickSafFolder: () -> Unit,
  onRescanFolders: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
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
            text = "Folder Musik (SAF)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text =
              if (isScanning) "Memindai folder audio…"
              else if (trackCount > 0) "$audioFolderCount folder · $trackCount lagu ditemukan"
              else message ?: "Hanya menampilkan folder yang berisi file audio.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (isScanning) {
          CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = onPickSafFolder,
          modifier = Modifier.testTag("saf_pick_folder_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.CreateNewFolder,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (hasSavedRoots) "Tambah Folder" else "Pilih Folder")
        }

        if (hasSavedRoots) {
          OutlinedButton(
            onClick = onRescanFolders,
            enabled = !isScanning,
            modifier = Modifier.testTag("saf_rescan_button"),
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
}

@Composable
private fun AudioFolderCard(
  folder: AudioFolder,
  canRemoveRoot: Boolean,
  onOpen: () -> Unit,
  onRemoveRoot: () -> Unit,
) {
  Card(
    onClick = onOpen,
    modifier = Modifier.fillMaxWidth().testTag("saf_folder_card_${folder.name}"),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Outlined.Folder,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(28.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = folder.name,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${folder.trackCount} lagu · ${folder.relativePath}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (canRemoveRoot) {
        IconButton(
          onClick = onRemoveRoot,
          modifier = Modifier.testTag("saf_remove_folder_${folder.name}"),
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

@Composable
fun AudioTrackRowCard(
  track: AudioTrack,
  isActive: Boolean,
  onClick: () -> Unit,
) {
  Card(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().testTag("track_row_${track.title}"),
    shape = RoundedCornerShape(14.dp),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
          else MaterialTheme.colorScheme.surfaceContainer
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = if (isActive) Icons.Outlined.GraphicEq else Icons.Outlined.MusicNote,
        contentDescription = null,
        tint =
          if (isActive) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(24.dp),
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
        val metaParts = buildList {
          add(track.folderName)
          add(track.extension)
          val sizeLabel = formatFileSize(track.sizeBytes)
          if (sizeLabel.isNotEmpty()) add(sizeLabel)
        }
        Text(
          text = metaParts.joinToString(" · "),
          style = MaterialTheme.typography.labelSmall,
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
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
fun PlaylistsScreen(
  playlists: List<PlaylistEntity>,
  onCreatePlaylist: (String, String) -> Unit,
  onDeletePlaylist: (Long) -> Unit,
  contentPadding: PaddingValues,
) {
  var showCreateDialog by remember { mutableStateOf(false) }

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
          body = "Ketuk New Playlist untuk mulai membuat koleksi lagu.",
        )
      }
    } else {
      items(playlists, key = { it.id }) { playlist ->
        Card(
          modifier = Modifier.fillMaxWidth().testTag("playlist_card_${playlist.id}"),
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
              modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  if (playlist.description.isNotBlank()) playlist.description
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
          shape = RoundedCornerShape(14.dp),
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
