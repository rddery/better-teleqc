package ca.betterteleqc.tv.core.data.local

import ca.betterteleqc.tv.core.data.cache.CachedFeed
import ca.betterteleqc.tv.core.model.Favorite
import ca.betterteleqc.tv.core.model.PlaybackProgress
import ca.betterteleqc.tv.core.model.TileKind
import ca.betterteleqc.tv.core.model.VideoRef
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds

internal fun CachedFeed.toEntity() = FeedCacheEntity(url = url, body = body, fetchedAtMs = fetchedAt.toEpochMilli())

internal fun FeedCacheEntity.toModel() =
    CachedFeed(url = url, body = body, fetchedAt = Instant.ofEpochMilli(fetchedAtMs))

internal fun PlaybackProgress.toEntity() =
    PlaybackProgressEntity(
        videoId = video.videoId,
        adConfigId = video.adConfigId,
        title = title,
        subtitle = subtitle,
        productSlug = productSlug,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        imageUrl = imageUrl,
        positionMs = position.inWholeMilliseconds,
        durationMs = duration.inWholeMilliseconds,
        updatedAtMs = updatedAt.toEpochMilli(),
    )

internal fun PlaybackProgressEntity.toModel() =
    PlaybackProgress(
        video = VideoRef(videoId = videoId, adConfigId = adConfigId),
        title = title,
        position = positionMs.milliseconds,
        duration = durationMs.milliseconds,
        updatedAt = Instant.ofEpochMilli(updatedAtMs),
        productSlug = productSlug,
        subtitle = subtitle,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        imageUrl = imageUrl,
    )

internal fun Favorite.toEntity() =
    FavoriteEntity(
        productSlug = productSlug,
        title = title,
        kind = kind.name,
        landscapeImageUrl = landscapeImageUrl,
        posterImageUrl = posterImageUrl,
        addedAtMs = addedAt.toEpochMilli(),
    )

/** An unknown [FavoriteEntity.kind] (written by a newer build, say) falls back to [TileKind.Series], never crashes. */
internal fun FavoriteEntity.toModel() =
    Favorite(
        productSlug = productSlug,
        title = title,
        kind = TileKind.entries.firstOrNull { it.name == kind } ?: TileKind.Series,
        addedAt = Instant.ofEpochMilli(addedAtMs),
        landscapeImageUrl = landscapeImageUrl,
        posterImageUrl = posterImageUrl,
    )
