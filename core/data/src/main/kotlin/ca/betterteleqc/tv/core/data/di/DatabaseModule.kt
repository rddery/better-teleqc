package ca.betterteleqc.tv.core.data.di

import android.content.Context
import androidx.room.Room
import ca.betterteleqc.tv.core.data.cache.FeedCache
import ca.betterteleqc.tv.core.data.local.FavoriteDao
import ca.betterteleqc.tv.core.data.local.FeedCacheDao
import ca.betterteleqc.tv.core.data.local.PlaybackProgressDao
import ca.betterteleqc.tv.core.data.local.RoomFavoritesRepository
import ca.betterteleqc.tv.core.data.local.RoomFeedCache
import ca.betterteleqc.tv.core.data.local.RoomProgressRepository
import ca.betterteleqc.tv.core.data.local.TeleQcDatabase
import ca.betterteleqc.tv.core.data.personal.FavoritesRepository
import ca.betterteleqc.tv.core.data.personal.ProgressRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DatabaseModule {
    @Binds
    abstract fun feedCache(impl: RoomFeedCache): FeedCache

    @Binds
    abstract fun progressRepository(impl: RoomProgressRepository): ProgressRepository

    @Binds
    abstract fun favoritesRepository(impl: RoomFavoritesRepository): FavoritesRepository

    companion object {
        // No fallbackToDestructiveMigration: favourites and progress must survive upgrades; add explicit migrations.
        @Provides
        @Singleton
        fun database(
            @ApplicationContext context: Context,
        ): TeleQcDatabase = Room.databaseBuilder(context, TeleQcDatabase::class.java, TeleQcDatabase.NAME).build()

        @Provides
        fun feedCacheDao(database: TeleQcDatabase): FeedCacheDao = database.feedCacheDao()

        @Provides
        fun progressDao(database: TeleQcDatabase): PlaybackProgressDao = database.progressDao()

        @Provides
        fun favoriteDao(database: TeleQcDatabase): FavoriteDao = database.favoriteDao()
    }
}
