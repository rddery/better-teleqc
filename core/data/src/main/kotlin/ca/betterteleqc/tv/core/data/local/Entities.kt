package ca.betterteleqc.tv.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "feed_cache")
internal data class FeedCacheEntity(
    @PrimaryKey val url: String,
    val body: String,
    @ColumnInfo(name = "fetched_at_ms") val fetchedAtMs: Long,
)

@Entity(
    tableName = "playback_progress",
    indices = [Index("updated_at_ms")],
)
internal data class PlaybackProgressEntity(
    @PrimaryKey @ColumnInfo(name = "video_id") val videoId: String,
    @ColumnInfo(name = "ad_config_id") val adConfigId: String?,
    val title: String,
    val subtitle: String?,
    @ColumnInfo(name = "product_slug") val productSlug: String?,
    @ColumnInfo(name = "season_number") val seasonNumber: Int?,
    @ColumnInfo(name = "episode_number") val episodeNumber: Int?,
    @ColumnInfo(name = "image_url") val imageUrl: String?,
    @ColumnInfo(name = "position_ms") val positionMs: Long,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long,
)

@Entity(
    tableName = "favorite",
    indices = [Index("added_at_ms")],
)
internal data class FavoriteEntity(
    @PrimaryKey @ColumnInfo(name = "product_slug") val productSlug: String,
    val title: String,
    /** `TileKind` name; read back leniently, see [toModel]. */
    val kind: String,
    @ColumnInfo(name = "landscape_image_url") val landscapeImageUrl: String?,
    @ColumnInfo(name = "poster_image_url") val posterImageUrl: String?,
    @ColumnInfo(name = "added_at_ms") val addedAtMs: Long,
)
