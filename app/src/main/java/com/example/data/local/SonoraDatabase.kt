package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    PlaylistEntity::class,
    FavoriteTrackEntity::class,
    PlaybackHistoryEntity::class,
    YouTubeMusicItemEntity::class,
    PlaylistTrackEntity::class,
  ],
  version = 3,
  exportSchema = false,
)
abstract class SonoraDatabase : RoomDatabase() {
  abstract fun musicLibraryDao(): MusicLibraryDao

  companion object {
    @Volatile private var INSTANCE: SonoraDatabase? = null

    private val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `youtube_music_items` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `url` TEXT NOT NULL,
              `title` TEXT NOT NULL,
              `artist` TEXT NOT NULL,
              `thumbnailUrl` TEXT,
              `itemType` TEXT NOT NULL,
              `addedAtMs` INTEGER NOT NULL
            )
            """
              .trimIndent()
          )
          db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_youtube_music_items_url` ON `youtube_music_items` (`url`)"
          )
        }
      }

    private val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `playlist_tracks` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `playlistId` INTEGER NOT NULL,
              `trackId` TEXT NOT NULL,
              `title` TEXT NOT NULL,
              `artist` TEXT NOT NULL,
              `folderName` TEXT NOT NULL,
              `extension` TEXT NOT NULL,
              `sizeBytes` INTEGER NOT NULL,
              `contentUri` TEXT NOT NULL,
              `lrcUri` TEXT,
              `addedAtMs` INTEGER NOT NULL
            )
            """
              .trimIndent()
          )
          db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId_trackId` ON `playlist_tracks` (`playlistId`, `trackId`)"
          )
        }
      }

    fun getInstance(context: Context): SonoraDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                SonoraDatabase::class.java,
                "sonora_library.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
