package ca.betterteleqc.tv.feature.player

import ca.betterteleqc.tv.core.player.PlaybackRequest
import kotlinx.serialization.Serializable

/** Type-safe navigation route for the player. */
@Serializable
data class PlayerRoute(
    val videoId: String,
    val title: String? = null,
    val adConfigId: String? = null,
    val isLive: Boolean = false,
) {
    fun toRequest() = PlaybackRequest(videoId = videoId, title = title, adConfigId = adConfigId, isLive = isLive)
}

/** Debug-only list of known-good streams, to test playback on a device (Phase 2). */
@Serializable
data object PlaybackLabRoute
