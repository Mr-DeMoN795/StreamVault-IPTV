package com.demon.streamvault.di

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.room.Room
import com.demon.streamvault.data.dao.CategoryDao
import com.demon.streamvault.data.dao.EpgProgramDao
import com.demon.streamvault.data.dao.FavoriteDao
import com.demon.streamvault.data.dao.MediaItemDao
import com.demon.streamvault.data.dao.SeriesContinueWatchingDao
import com.demon.streamvault.data.dao.ServiceAccountDao
import com.demon.streamvault.data.dao.StreamSourceDao
import com.demon.streamvault.data.dao.WatchHistoryDao
import com.demon.streamvault.data.database.Migrations
import com.demon.streamvault.data.database.StreamVaultDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): StreamVaultDatabase {
        val builder = Room.databaseBuilder(
            context,
            StreamVaultDatabase::class.java,
            "streamvault_database"
        )
                    .addMigrations(
                        Migrations.MIGRATION_1_2,
                        Migrations.MIGRATION_2_3,
                        Migrations.MIGRATION_3_4,
                        Migrations.MIGRATION_4_5,
                        Migrations.MIGRATION_5_6,
                        Migrations.MIGRATION_6_7,
                        Migrations.MIGRATION_7_8,
                        Migrations.MIGRATION_8_9,
                        Migrations.MIGRATION_9_10,
                        Migrations.MIGRATION_10_11,
                        Migrations.MIGRATION_11_12,
                        Migrations.MIGRATION_12_13,
                        Migrations.MIGRATION_13_14,
                        Migrations.MIGRATION_14_15
                    )

        // IMPORTANT for backups/restores:
        // Destructive migration will wipe a restored database on next launch if a migration is missing.
        // Keep it only in DEBUG builds.
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggable) {
            builder.fallbackToDestructiveMigration()
        }

        return builder.build()
    }

    @Provides
    fun provideServiceAccountDao(database: StreamVaultDatabase): ServiceAccountDao {
        return database.serviceAccountDao()
    }

    @Provides
    fun provideCategoryDao(database: StreamVaultDatabase): CategoryDao {
        return database.categoryDao()
    }

    @Provides
    fun provideMediaItemDao(database: StreamVaultDatabase): MediaItemDao {
        return database.mediaItemDao()
    }

    @Provides
    fun provideStreamSourceDao(database: StreamVaultDatabase): StreamSourceDao {
        return database.streamSourceDao()
    }

    @Provides
    fun provideEpgProgramDao(database: StreamVaultDatabase): EpgProgramDao {
        return database.epgProgramDao()
    }

    @Provides
    fun provideFavoriteDao(database: StreamVaultDatabase): FavoriteDao {
        return database.favoriteDao()
    }

    @Provides
    fun provideWatchHistoryDao(database: StreamVaultDatabase): WatchHistoryDao {
        return database.watchHistoryDao()
    }

    @Provides
    fun provideSeriesContinueWatchingDao(database: StreamVaultDatabase): SeriesContinueWatchingDao {
        return database.seriesContinueWatchingDao()
    }
}
