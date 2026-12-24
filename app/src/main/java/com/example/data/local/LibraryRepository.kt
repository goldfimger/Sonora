package com.example.data.local

import com.example.domain.model.AudioTrack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class LibraryRepository(private val dao: MusicLibraryDao) {
  val playlists: Flow<List<PlaylistEntity>> = dao.observePlaylists()
  val favorites: Flow<List<FavoriteTrackEntity>> = dao.observeFavorites()
  val recentlyPlayed: Flow<List<PlaybackHistoryEntity>> = dao.observeRecentlyPlayed()
  val mostPlayed: Flow<List<PlaybackHistoryEntity>> = dao.observeMostPlayed()
  val youTubeMusicItems: Flow<List<YouTubeMusicItemEntity>> = dao.observeYouTubeMusicItems()
  val allPlaylistTracks: Flow<List<PlaylistTrackEntity>> = dao.observeAllPlaylistTracks()

  fun observePlaylistTracks(playlistId: Long): Flow<List<PlaylistTrackEntity>> =
    dao.observePlaylistTracks(playlistId)

  suspend fun createPlaylist(name: String, description: String = ""): Long {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return -1L
    return dao.insertPlaylist(PlaylistEntity(name = cleanName, description = description.trim()))
  }

  suspend fun deletePlaylist(playlistId: Long) {
    dao.deleteTracksForPlaylist(playlistId)
    dao.deletePlaylistById(playlistId)
  }

  suspend fun addTrackToPlaylist(playlistId: Long, track: AudioTrack): Boolean {
    val rowId =
      dao.insertPlaylistTrack(
        PlaylistTrackEntity(
          playlistId = playlistId,
          trackId = track.id,
          title = track.title,
          artist = track.artist,
          folderName = track.folderName,
          extension = track.extension,
          sizeBytes = track.sizeBytes,
          contentUri = track.contentUri,
          lrcUri = track.lrcUri,
        )
      )
    val count = dao.countPlaylistTracks(playlistId)
    dao.updatePlaylistTrackCount(playlistId, count)
    return rowId != -1L
  }

  suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
    dao.deletePlaylistTrack(playlistId, trackId)
    val count = dao.countPlaylistTracks(playlistId)
    dao.updatePlaylistTrackCount(playlistId, count)
  }

  suspend fun removeTrackFromAllPlaylists(trackId: String) {
    dao.deletePlaylistTracksByTrackId(trackId)
    val allPlaylists = dao.observePlaylists().first()
    for (playlist in allPlaylists) {
      val count = dao.countPlaylistTracks(playlist.id)
      if (count != playlist.trackCount) {
        dao.updatePlaylistTrackCount(playlist.id, count)
      }
    }
  }

  suspend fun saveYouTubeMusicItem(item: YouTubeMusicItemEntity): Long {
    return dao.insertYouTubeMusicItem(item)
  }

  suspend fun deleteYouTubeMusicItem(itemId: Long) {
    dao.deleteYouTubeMusicItemById(itemId)
  }
}
