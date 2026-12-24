package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val description: String = "",
  val trackCount: Int = 0,
  val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "favorite_tracks",
  indices = [Index(value = ["mediaStoreId"], unique = true)],
)
data class FavoriteTrackEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val mediaStoreId: Long,
  val title: String,
  val artist: String,
  val addedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "playback_history",
  indices = [Index(value = ["mediaStoreId"], unique = true)],
)
data class PlaybackHistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val mediaStoreId: Long,
  val title: String,
  val artist: String,
  val playCount: Int = 1,
  val lastPlayedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "youtube_music_items",
  indices = [Index(value = ["url"], unique = true)],
)
data class YouTubeMusicItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val url: String,
  val title: String,
  val artist: String,
  val thumbnailUrl: String? = null,
  val itemType: String = "TRACK",
  val addedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "playlist_tracks",
  indices = [Index(value = ["playlistId", "trackId"], unique = true)],
)
data class PlaylistTrackEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val playlistId: Long,
  val trackId: String,
  val title: String,
  val artist: String,
  val folderName: String,
  val extension: String,
  val sizeBytes: Long,
  val contentUri: String,
  val lrcUri: String? = null,
  val addedAtMs: Long = System.currentTimeMillis(),
)
