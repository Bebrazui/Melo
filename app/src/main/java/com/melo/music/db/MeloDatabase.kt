package com.melo.music.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        HistoryEntity::class,
        PlayCountEntity::class,
        PlaylistEntity::class,
        StreamCacheEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class MeloDatabase : RoomDatabase() {

    abstract fun favoritesDao(): FavoritesDao
    abstract fun historyDao(): HistoryDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun streamCacheDao(): StreamCacheDao

    companion object {
        @Volatile
        private var INSTANCE: MeloDatabase? = null

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlists` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `isPublic` INTEGER NOT NULL DEFAULT 0, `tracksJson` TEXT NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `stream_cache` (`url` TEXT NOT NULL, `audioUrl` TEXT NOT NULL, `altAudioUrlsJson` TEXT NOT NULL, `title` TEXT NOT NULL, `uploader` TEXT, `durationSeconds` INTEGER NOT NULL, `thumbnailUrl` TEXT, `source` TEXT NOT NULL, `cachedAtMs` INTEGER NOT NULL, PRIMARY KEY(`url`))"
                )
            }
        }

        fun getInstance(context: Context): MeloDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MeloDatabase::class.java,
                    "melo.db"
                )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build().also { INSTANCE = it }
            }
        }
    }
}
