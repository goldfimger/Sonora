package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicLibraryDao {
  @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
  fun observePlaylists(): Flow<List<PlaylistEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylist(playlist: PlaylistEntity): Long

  @Query("DELETE FROM playlists WHERE id = :playlistId")
  suspend fun deletePlaylistById(playlistId: Long)

  @Query("SELECT * FROM favorite_tracks ORDER BY addedAtMs DESC")
  fun observeFavorites(): Flow<List<FavoriteTrackEntity>>

  @Query("SELECT * FROM playback_history ORDER BY lastPlayedAtMs DESC LIMIT 50")
  fun observeRecentlyPlayed(): Flow<List<PlaybackHistoryEntity>>

  @Query("SELECT * FROM playback_history ORDER BY playCount DESC, lastPlayedAtMs DESC LIMIT 50")
  fun observeMostPlayed(): Flow<List<PlaybackHistoryEntity>>

  @Query("SELECT * FROM youtube_music_items ORDER BY addedAtMs DESC")
  fun observeYouTubeMusicItems(): Flow<List<YouTubeMusicItemEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertYouTubeMusicItem(item: YouTubeMusicItemEntity): Long

  @Query("DELETE FROM youtube_music_items WHERE id = :itemId")
  suspend fun deleteYouTubeMusicItemById(itemId: Long)

  @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY addedAtMs ASC")
  fun observePlaylistTracks(playlistId: Long): Flow<List<PlaylistTrackEntity>>

  @Query("SELECT * FROM playlist_tracks ORDER BY addedAtMs ASC")
  fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertPlaylistTrack(item: PlaylistTrackEntity): Long

  @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
  suspend fun deletePlaylistTrack(playlistId: Long, trackId: String)

  @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
  suspend fun deleteTracksForPlaylist(playlistId: Long)

  @Query("DELETE FROM playlist_tracks WHERE trackId = :trackId")
  suspend fun deletePlaylistTracksByTrackId(trackId: String)

  @Query("SELECT COUNT(*) FROM playlist_tracks WHERE playlistId = :playlistId")
  suspend fun countPlaylistTracks(playlistId: Long): Int

  @Query("UPDATE playlists SET trackCount = :count WHERE id = :playlistId")
  suspend fun updatePlaylistTrackCount(playlistId: Long, count: Int)
}
