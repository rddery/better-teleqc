package ca.betterteleqc.tv.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
internal interface FeedCacheDao {
    @Query("SELECT * FROM feed_cache WHERE url = :url")
    suspend fun get(url: String): FeedCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FeedCacheEntity)

    @Query("DELETE FROM feed_cache WHERE fetched_at_ms < :cutoffMs")
    suspend fun deleteOlderThan(cutoffMs: Long): Int

    @Query("DELETE FROM feed_cache")
    suspend fun clear()
}

@Dao
internal interface PlaybackProgressDao {
    @Query("SELECT * FROM playback_progress WHERE video_id = :videoId")
    fun observe(videoId: String): Flow<PlaybackProgressEntity?>

    /** Every row, most recently updated first; the continue-watching rules are applied in Kotlin. */
    @Query("SELECT * FROM playback_progress ORDER BY updated_at_ms DESC, video_id")
    fun observeAll(): Flow<List<PlaybackProgressEntity>>

    /** One show's rows (its episodes), most recently updated first. */
    @Query("SELECT * FROM playback_progress WHERE product_slug = :productSlug ORDER BY updated_at_ms DESC, video_id")
    fun observeProduct(productSlug: String): Flow<List<PlaybackProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PlaybackProgressEntity)

    @Query("DELETE FROM playback_progress WHERE video_id = :videoId")
    suspend fun delete(videoId: String)

    @Query("DELETE FROM playback_progress")
    suspend fun clear()
}

@Dao
internal abstract class FavoriteDao {
    @Query("SELECT * FROM favorite ORDER BY added_at_ms DESC, product_slug")
    abstract fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite WHERE product_slug = :productSlug)")
    abstract fun observeIsFavorite(productSlug: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite WHERE product_slug = :productSlug)")
    abstract suspend fun isFavorite(productSlug: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsert(entity: FavoriteEntity)

    @Query("DELETE FROM favorite WHERE product_slug = :productSlug")
    abstract suspend fun delete(productSlug: String)

    /** Adds [entity] or removes it if already there, atomically; returns true if it is a favourite afterwards. */
    @Transaction
    open suspend fun toggle(entity: FavoriteEntity): Boolean {
        val exists = isFavorite(entity.productSlug)
        if (exists) delete(entity.productSlug) else upsert(entity)
        return !exists
    }
}
