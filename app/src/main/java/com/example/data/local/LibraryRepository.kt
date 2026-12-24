package com.example.data.local

import kotlinx.coroutines.flow.Flow

class LibraryRepository(private val dao: MusicLibraryDao) {
  val playlists: Flow<List<PlaylistEntity>> = dao.observePlaylists()
  val favorites: Flow<List<FavoriteTrackEntity>> = dao.observeFavorites()
  val recentlyPlayed: Flow<List<PlaybackHistoryEntity>> = dao.observeRecentlyPlayed()
  val mostPlayed: Flow<List<PlaybackHistoryEntity>> = dao.observeMostPlayed()
  val youTubeMusicItems: Flow<List<YouTubeMusicItemEntity>> = dao.observeYouTubeMusicItems()

  suspend fun createPlaylist(name: String, description: String = ""): Boolean {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return false
    dao.insertPlaylist(PlaylistEntity(name = cleanName, description = description.trim()))
    return true
  }

  suspend fun deletePlaylist(playlistId: Long) {
    dao.deletePlaylistById(playlistId)
  }

  suspend fun saveYouTubeMusicItem(item: YouTubeMusicItemEntity): Long {
    return dao.insertYouTubeMusicItem(item)
  }

  suspend fun deleteYouTubeMusicItem(itemId: Long) {
    dao.deleteYouTubeMusicItemById(itemId)
  }
}
