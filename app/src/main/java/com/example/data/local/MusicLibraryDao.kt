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
}
