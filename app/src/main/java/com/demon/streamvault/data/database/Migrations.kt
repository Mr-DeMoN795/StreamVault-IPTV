package com.demon.streamvault.data.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Add playbackPosition column to channels table
            database.execSQL(
                "ALTER TABLE channels ADD COLUMN playbackPosition INTEGER NOT NULL DEFAULT 0"
            )
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Drop old M3U tables
            database.execSQL("DROP TABLE IF EXISTS channels")
            database.execSQL("DROP TABLE IF EXISTS playlists")
            
            // Create new Xtream Codes tables
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS live_channels (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    streamId TEXT NOT NULL,
                    name TEXT NOT NULL,
                    categoryId TEXT NOT NULL,
                    categoryName TEXT,
                    logo TEXT,
                    streamUrl TEXT NOT NULL,
                    added INTEGER,
                    isFavorite INTEGER NOT NULL DEFAULT 0,
                    lastWatchedAt INTEGER,
                    playbackPosition INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            
            database.execSQL("CREATE INDEX IF NOT EXISTS index_live_channels_categoryId ON live_channels(categoryId)")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_live_channels_streamId ON live_channels(streamId)")
            
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS movies (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    streamId TEXT NOT NULL,
                    name TEXT NOT NULL,
                    categoryId TEXT NOT NULL,
                    categoryName TEXT,
                    poster TEXT,
                    backdrop TEXT,
                    plot TEXT,
                    rating TEXT,
                    releaseDate TEXT,
                    duration TEXT,
                    streamUrl TEXT NOT NULL,
                    added INTEGER NOT NULL,
                    isFavorite INTEGER NOT NULL DEFAULT 0,
                    lastWatchedAt INTEGER,
                    playbackPosition INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            
            database.execSQL("CREATE INDEX IF NOT EXISTS index_movies_categoryId ON movies(categoryId)")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_movies_streamId ON movies(streamId)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_movies_added ON movies(added)")
            
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS series (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    seriesId TEXT NOT NULL,
                    name TEXT NOT NULL,
                    categoryId TEXT NOT NULL,
                    categoryName TEXT,
                    poster TEXT,
                    backdrop TEXT,
                    plot TEXT,
                    rating TEXT,
                    releaseDate TEXT,
                    added INTEGER NOT NULL,
                    isFavorite INTEGER NOT NULL DEFAULT 0,
                    lastWatchedAt INTEGER
                )
            """.trimIndent())
            
            database.execSQL("CREATE INDEX IF NOT EXISTS index_series_categoryId ON series(categoryId)")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_series_seriesId ON series(seriesId)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_series_added ON series(added)")
            
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS episodes (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    episodeId TEXT NOT NULL,
                    seriesId TEXT NOT NULL,
                    title TEXT NOT NULL,
                    season INTEGER NOT NULL,
                    episodeNum INTEGER NOT NULL,
                    containerExtension TEXT NOT NULL,
                    streamUrl TEXT NOT NULL,
                    plot TEXT,
                    duration TEXT,
                    added INTEGER,
                    isFavorite INTEGER NOT NULL DEFAULT 0,
                    lastWatchedAt INTEGER,
                    playbackPosition INTEGER NOT NULL DEFAULT 0,
                    FOREIGN KEY(seriesId) REFERENCES series(seriesId) ON DELETE CASCADE
                )
            """.trimIndent())
            
            database.execSQL("CREATE INDEX IF NOT EXISTS index_episodes_seriesId ON episodes(seriesId)")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_episodes_episodeId ON episodes(episodeId)")
            
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS categories (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    categoryId TEXT NOT NULL,
                    categoryName TEXT NOT NULL,
                    type TEXT NOT NULL,
                    parentId INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_categories_categoryId ON categories(categoryId)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_categories_type ON categories(type)")
            
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS favorites (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    type TEXT NOT NULL,
                    itemId TEXT NOT NULL,
                    addedAt INTEGER NOT NULL
                )
            """.trimIndent())
            
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_favorites_type_itemId ON favorites(type, itemId)")
            
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS watch_history (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    type TEXT NOT NULL,
                    itemId TEXT NOT NULL,
                    lastPosition INTEGER NOT NULL DEFAULT 0,
                    updatedAt INTEGER NOT NULL
                )
            """.trimIndent())
            
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_watch_history_type_itemId ON watch_history(type, itemId)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_watch_history_updatedAt ON watch_history(updatedAt)")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Update favorites and watch_history to use ContentType enum
            // Since we're using TypeConverter, Room handles the conversion automatically
            // No SQL changes needed - just ensure TypeConverters are applied
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Make categoryId nullable in live_channels, movies, and series tables
            // SQLite doesn't support ALTER COLUMN, so we need to recreate tables
            
            // 1. Live Channels
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS live_channels_new (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    streamId TEXT NOT NULL,
                    name TEXT NOT NULL,
                    categoryId TEXT,
                    categoryName TEXT,
                    logo TEXT,
                    streamUrl TEXT NOT NULL,
                    added INTEGER,
                    isFavorite INTEGER NOT NULL DEFAULT 0,
                    lastWatchedAt INTEGER,
                    playbackPosition INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            database.execSQL("INSERT INTO live_channels_new SELECT * FROM live_channels")
            database.execSQL("DROP TABLE live_channels")
            database.execSQL("ALTER TABLE live_channels_new RENAME TO live_channels")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_live_channels_categoryId ON live_channels(categoryId)")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_live_channels_streamId ON live_channels(streamId)")
            
            // 2. Movies
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS movies_new (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    streamId TEXT NOT NULL,
                    name TEXT NOT NULL,
                    categoryId TEXT,
                    categoryName TEXT,
                    poster TEXT,
                    backdrop TEXT,
                    plot TEXT,
                    rating TEXT,
                    releaseDate TEXT,
                    duration TEXT,
                    streamUrl TEXT NOT NULL,
                    added INTEGER NOT NULL,
                    isFavorite INTEGER NOT NULL DEFAULT 0,
                    lastWatchedAt INTEGER,
                    playbackPosition INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            database.execSQL("INSERT INTO movies_new SELECT * FROM movies")
            database.execSQL("DROP TABLE movies")
            database.execSQL("ALTER TABLE movies_new RENAME TO movies")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_movies_categoryId ON movies(categoryId)")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_movies_streamId ON movies(streamId)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_movies_added ON movies(added)")
            
            // 3. Series
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS series_new (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    seriesId TEXT NOT NULL,
                    name TEXT NOT NULL,
                    categoryId TEXT,
                    categoryName TEXT,
                    poster TEXT,
                    backdrop TEXT,
                    plot TEXT,
                    rating TEXT,
                    releaseDate TEXT,
                    added INTEGER NOT NULL,
                    isFavorite INTEGER NOT NULL DEFAULT 0,
                    lastWatchedAt INTEGER
                )
            """.trimIndent())
            database.execSQL("INSERT INTO series_new SELECT * FROM series")
            database.execSQL("DROP TABLE series")
            database.execSQL("ALTER TABLE series_new RENAME TO series")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_series_categoryId ON series(categoryId)")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_series_seriesId ON series(seriesId)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_series_added ON series(added)")
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Add richer metadata fields for Movies and Series.
            // These columns are nullable because many providers omit them.
            database.execSQL("ALTER TABLE movies ADD COLUMN cast TEXT")
            database.execSQL("ALTER TABLE movies ADD COLUMN director TEXT")
            database.execSQL("ALTER TABLE movies ADD COLUMN genre TEXT")

            database.execSQL("ALTER TABLE series ADD COLUMN cast TEXT")
            database.execSQL("ALTER TABLE series ADD COLUMN director TEXT")
            database.execSQL("ALTER TABLE series ADD COLUMN genre TEXT")
            database.execSQL("ALTER TABLE series ADD COLUMN youtubeTrailer TEXT")
            database.execSQL("ALTER TABLE series ADD COLUMN episodeRunTime TEXT")
        }
    }

    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Add name indexes for faster search/sort on large datasets.
            database.execSQL("CREATE INDEX IF NOT EXISTS index_live_channels_name ON live_channels(name)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_movies_name ON movies(name)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_series_name ON series(name)")
        }
    }

    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Persist seriesId on episode history entries so series history survives missing episodes.
            database.execSQL("ALTER TABLE watch_history ADD COLUMN seriesId TEXT")
        }
    }

    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Full schema replacement for provider-agnostic data model.
            database.execSQL("DROP TABLE IF EXISTS live_channels")
            database.execSQL("DROP TABLE IF EXISTS movies")
            database.execSQL("DROP TABLE IF EXISTS series")
            database.execSQL("DROP TABLE IF EXISTS episodes")
            database.execSQL("DROP TABLE IF EXISTS categories")
            database.execSQL("DROP TABLE IF EXISTS favorites")
            database.execSQL("DROP TABLE IF EXISTS watch_history")

            database.execSQL("""
                CREATE TABLE IF NOT EXISTS service_accounts (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    providerType TEXT NOT NULL,
                    name TEXT NOT NULL,
                    baseUrl TEXT,
                    username TEXT,
                    password TEXT,
                    token TEXT,
                    enabled INTEGER NOT NULL DEFAULT 1,
                    lastSync INTEGER,
                    lastError TEXT
                )
            """.trimIndent())
            database.execSQL("CREATE INDEX IF NOT EXISTS index_service_accounts_providerType ON service_accounts(providerType)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_service_accounts_enabled ON service_accounts(enabled)")

            database.execSQL("""
                CREATE TABLE IF NOT EXISTS categories (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    serviceId INTEGER NOT NULL,
                    type TEXT NOT NULL,
                    name TEXT NOT NULL,
                    `order` INTEGER NOT NULL DEFAULT 0,
                    externalId TEXT
                )
            """.trimIndent())
            database.execSQL("CREATE INDEX IF NOT EXISTS index_categories_serviceId_type ON categories(serviceId, type)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_categories_serviceId_name ON categories(serviceId, name)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_categories_externalId ON categories(externalId)")

            database.execSQL("""
                CREATE TABLE IF NOT EXISTS media_items (
                    uid INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    serviceId INTEGER NOT NULL,
                    providerItemId TEXT NOT NULL,
                    categoryId INTEGER,
                    type TEXT NOT NULL,
                    title TEXT NOT NULL,
                    logo TEXT,
                    poster TEXT,
                    backdrop TEXT,
                    plot TEXT,
                    cast TEXT,
                    director TEXT,
                    genre TEXT,
                    rating TEXT,
                    releaseDate TEXT,
                    duration TEXT,
                    trailer TEXT,
                    episodeRunTime TEXT,
                    season INTEGER,
                    episodeNum INTEGER,
                    parentItemId INTEGER,
                    primaryStreamUrl TEXT,
                    primaryStreamFormat TEXT,
                    isFavorite INTEGER NOT NULL DEFAULT 0,
                    lastWatchedAt INTEGER,
                    playbackPosition INTEGER NOT NULL DEFAULT 0,
                    addedAt INTEGER,
                    providerAddedAt INTEGER,
                    updatedAt INTEGER NOT NULL
                )
            """.trimIndent())
            database.execSQL("CREATE INDEX IF NOT EXISTS index_media_items_serviceId_type ON media_items(serviceId, type)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_media_items_categoryId ON media_items(categoryId)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_media_items_serviceId_type_title ON media_items(serviceId, type, title)")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_media_items_serviceId_providerItemId ON media_items(serviceId, providerItemId)")

            database.execSQL("""
                CREATE TABLE IF NOT EXISTS stream_sources (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    mediaItemId INTEGER NOT NULL,
                    url TEXT NOT NULL,
                    headersJson TEXT,
                    userAgent TEXT,
                    drmLicenseUrl TEXT,
                    format TEXT
                )
            """.trimIndent())
            database.execSQL("CREATE INDEX IF NOT EXISTS index_stream_sources_mediaItemId ON stream_sources(mediaItemId)")

            database.execSQL("""
                CREATE TABLE IF NOT EXISTS epg_programs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    serviceId INTEGER NOT NULL,
                    channelMediaItemId INTEGER NOT NULL,
                    start INTEGER NOT NULL,
                    end INTEGER NOT NULL,
                    title TEXT NOT NULL,
                    description TEXT
                )
            """.trimIndent())
            database.execSQL("CREATE INDEX IF NOT EXISTS index_epg_programs_serviceId ON epg_programs(serviceId)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_epg_programs_channelMediaItemId_start ON epg_programs(channelMediaItemId, start)")

            database.execSQL("""
                CREATE TABLE IF NOT EXISTS favorites (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    serviceId INTEGER NOT NULL,
                    mediaItemId INTEGER NOT NULL,
                    type TEXT NOT NULL,
                    addedAt INTEGER NOT NULL
                )
            """.trimIndent())
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_favorites_serviceId_mediaItemId ON favorites(serviceId, mediaItemId)")

            database.execSQL("""
                CREATE TABLE IF NOT EXISTS watch_history (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    serviceId INTEGER NOT NULL,
                    mediaItemId INTEGER NOT NULL,
                    type TEXT NOT NULL,
                    parentItemId INTEGER,
                    lastPosition INTEGER NOT NULL DEFAULT 0,
                    updatedAt INTEGER NOT NULL
                )
            """.trimIndent())
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_watch_history_serviceId_mediaItemId ON watch_history(serviceId, mediaItemId)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_watch_history_updatedAt ON watch_history(updatedAt)")
        }
    }

    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Add connection status fields to service_accounts. Keep legacy columns for compatibility.
            database.execSQL("ALTER TABLE service_accounts ADD COLUMN isEnabled INTEGER NOT NULL DEFAULT 1")
            database.execSQL("ALTER TABLE service_accounts ADD COLUMN status TEXT NOT NULL DEFAULT 'DISCONNECTED'")
            database.execSQL("ALTER TABLE service_accounts ADD COLUMN lastSyncAt INTEGER")

            // Best-effort migration from legacy columns.
            database.execSQL("UPDATE service_accounts SET isEnabled = enabled WHERE isEnabled IS NULL")
            database.execSQL("UPDATE service_accounts SET lastSyncAt = lastSync WHERE lastSyncAt IS NULL")

            database.execSQL("CREATE INDEX IF NOT EXISTS index_service_accounts_isEnabled ON service_accounts(isEnabled)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_service_accounts_status ON service_accounts(status)")
        }
    }

    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Normalize legacy/pluralized content type strings.
            val tables = listOf("categories", "media_items", "favorites", "watch_history")
            tables.forEach { table ->
                database.execSQL("UPDATE $table SET type = 'MOVIE' WHERE type = 'MOVIES'")
                database.execSQL("UPDATE $table SET type = 'SERIES' WHERE type = 'SHOWS'")
            }
        }
    }

    val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Backfill addedAt for existing items so Recently Added works.
            database.execSQL(
                "UPDATE media_items SET addedAt = updatedAt " +
                    "WHERE addedAt IS NULL AND updatedAt IS NOT NULL"
            )
        }
    }

    val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Add providerAddedAt column for provider-native "added" timestamps.
            database.execSQL("ALTER TABLE media_items ADD COLUMN providerAddedAt INTEGER")
            // Backfill from addedAt if present.
            database.execSQL(
                "UPDATE media_items SET providerAddedAt = addedAt " +
                    "WHERE providerAddedAt IS NULL AND addedAt IS NOT NULL"
            )
        }
    }

    val MIGRATION_13_14 = object : Migration(13, 14) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS series_continue_watching (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    serviceId INTEGER NOT NULL,
                    seriesId INTEGER NOT NULL,
                    currentEpisodeId INTEGER NOT NULL,
                    positionMs INTEGER NOT NULL DEFAULT 0,
                    durationMs INTEGER NOT NULL DEFAULT 0,
                    updatedAt INTEGER NOT NULL,
                    seasonNumber INTEGER,
                    episodeNumber INTEGER,
                    episodeTitle TEXT,
                    seriesTitle TEXT,
                    posterUrl TEXT
                )
                """.trimIndent()
            )
            database.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_series_continue_watching_serviceId_seriesId " +
                    "ON series_continue_watching(serviceId, seriesId)"
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS index_series_continue_watching_updatedAt " +
                    "ON series_continue_watching(updatedAt)"
            )
        }
    }

    val MIGRATION_14_15 = object : Migration(14, 15) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE media_items ADD COLUMN searchTitle TEXT NOT NULL DEFAULT ''")
            database.execSQL(
                "UPDATE media_items SET searchTitle = LOWER(TRIM(title)) " +
                    "WHERE searchTitle IS NULL OR searchTitle = ''"
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS index_media_items_serviceId_type_searchTitle " +
                    "ON media_items(serviceId, type, searchTitle)"
            )
        }
    }
}
