package ca.betterteleqc.tv.feature.player

import ca.betterteleqc.tv.core.model.PlayNext
import ca.betterteleqc.tv.core.model.Playable
import ca.betterteleqc.tv.core.model.VideoRef
import ca.betterteleqc.tv.core.player.PlaybackRequest
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.milliseconds

/**
 * Type-safe navigation route for the player: a [Playable] flattened into navigation arguments (they survive
 * process death), or a live channel. Build it with [of] or [live].
 */
@Serializable
data class PlayerRoute(
    val videoId: String,
    val adConfigId: String? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val productSlug: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val imageUrl: String? = null,
    val durationMs: Long? = null,
    val playNextFeedUrl: String? = null,
    val playNextAtMs: Long? = null,
    val isLive: Boolean = false,
) {
    fun toRequest() = PlaybackRequest(videoId = videoId, title = title, adConfigId = adConfigId, isLive = isLive)

    /** What to save and chain; null for live, which is neither saved nor followed by a next episode. */
    fun toPlayable(): Playable? =
        if (isLive) {
            null
        } else {
            Playable(
                video = VideoRef(videoId, adConfigId),
                title = title.orEmpty(),
                subtitle = subtitle,
                productSlug = productSlug,
                seasonNumber = seasonNumber,
                episodeNumber = episodeNumber,
                imageUrl = imageUrl,
                duration = durationMs?.milliseconds,
                playNext = playNextFeedUrl?.let { PlayNext(it, playNextAtMs?.milliseconds) },
            )
        }

    companion object {
        fun of(playable: Playable) =
            PlayerRoute(
                videoId = playable.video.videoId,
                adConfigId = playable.video.adConfigId,
                title = playable.title,
                subtitle = playable.subtitle,
                productSlug = playable.productSlug,
                seasonNumber = playable.seasonNumber,
                episodeNumber = playable.episodeNumber,
                imageUrl = playable.imageUrl,
                durationMs = playable.duration?.inWholeMilliseconds,
                playNextFeedUrl = playable.playNext?.feedUrl,
                playNextAtMs = playable.playNext?.showAt?.inWholeMilliseconds,
            )

        /** Live channels never send an ad configuration (the Playback API answers 502 with one). */
        fun live(
            videoId: String,
            channelName: String,
        ) = PlayerRoute(videoId = videoId, title = channelName, isLive = true)
    }
}

/** Debug-only list of known-good streams, to test playback on a device (Phase 2). */
@Serializable
data object PlaybackLabRoute
