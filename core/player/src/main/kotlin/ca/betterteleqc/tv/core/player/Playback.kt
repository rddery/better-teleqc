package ca.betterteleqc.tv.core.player

import ca.betterteleqc.tv.core.player.brightcove.AdBreak

/**
 * What to play. [videoId] is a Brightcove id (`6406690553112`) or reference id (`ref:100771740`),
 * as found in `extensions.brightcove.video_id` of the Télé-Québec feeds.
 */
data class PlaybackRequest(
    val videoId: String,
    val title: String? = null,
    /** SSAI ad configuration (`extensions.brightcove.ad_config_id`). Ignored for live: it breaks live (502). */
    val adConfigId: String? = null,
    val isLive: Boolean = false,
)

/** A resolved, playable stream. */
data class PlaybackSource(
    val videoId: String,
    val uri: String,
    val format: StreamFormat,
    /** Widevine license URL, or null for a clear stream. */
    val widevineLicenseUrl: String?,
    val textTracks: List<TextTrack>,
    val title: String?,
    val isLive: Boolean,
    val durationMs: Long?,
    /** SSAI ad breaks in the stitched timeline (from the VMAP); empty when there are no server-side ads. */
    val adBreaks: List<AdBreak> = emptyList(),
)

enum class StreamFormat { DASH, HLS, PROGRESSIVE }

data class TextTrack(
    val uri: String,
    val language: String?,
    val label: String?,
    val isCaptions: Boolean,
    val isDefault: Boolean,
)

sealed interface PlaybackResult {
    data class Success(
        val source: PlaybackSource,
    ) : PlaybackResult

    data class Failure(
        val error: PlaybackError,
    ) : PlaybackResult
}

sealed interface PlaybackError {
    /** Brightcove `ACCESS_DENIED / CLIENT_GEO`: VOD is limited to Canada. */
    data class GeoBlocked(
        val clientGeo: String?,
    ) : PlaybackError

    data object NotFound : PlaybackError

    /** Brightcove `ACCESS_DENIED` for a video outside its availability window (not yet published, expired). */
    data object NotAvailable : PlaybackError

    /** The response had sources, but none this device can play (e.g. DRM-only without Widevine). */
    data object NoPlayableSource : PlaybackError

    data class Server(
        val httpCode: Int,
        val errorCode: String?,
    ) : PlaybackError

    data class Network(
        val cause: Throwable,
    ) : PlaybackError

    /** 200 with a body that is not a Playback API video. */
    data class UnexpectedResponse(
        val cause: Throwable,
    ) : PlaybackError
}
