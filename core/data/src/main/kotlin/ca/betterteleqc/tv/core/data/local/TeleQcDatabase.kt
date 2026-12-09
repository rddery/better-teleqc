package ca.betterteleqc.tv.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * On-device store: cached feed bodies, watch progress and favourites (the app has no login).
 * Favourites and progress are user data: never add a destructive migration fallback, write explicit migrations and
 * commit the exported schema (`core/data/schemas`).
 */
@Database(
    entities = [FeedCacheEntity::class, PlaybackProgressEntity::class, FavoriteEntity::class],
    version = 1,
    exportSchema = true,
)
internal abstract class TeleQcDatabase : RoomDatabase() {
    abstract fun feedCacheDao(): FeedCacheDao

    abstract fun progressDao(): PlaybackProgressDao

    abstract fun favoriteDao(): FavoriteDao

    companion object {
        const val NAME = "teleqc.db"
    }
}
