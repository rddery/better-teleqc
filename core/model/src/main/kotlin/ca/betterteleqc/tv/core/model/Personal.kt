package ca.betterteleqc.tv.core.model

import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** Local watch progress (no account): one row per video. */
data class PlaybackProgress(
    val video: VideoRef,
    val title: String,
    val position: Duration,
    val duration: Duration,
    val updatedAt: Instant,
    val productSlug: String? = null,
    val subtitle: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val imageUrl: String? = null,
) {
    val fraction: Float
        get() = if (duration.isPositive()) (position / duration).toFloat().coerceIn(0f, 1f) else 0f

    /** Credits are usually the last minutes: past 95 % or under 2 min left counts as watched. */
    val isFinished: Boolean
        get() = duration.isPositive() && (fraction >= FINISHED_FRACTION || duration - position <= FINISHED_REMAINING)

    private companion object {
        const val FINISHED_FRACTION = 0.95f
        val FINISHED_REMAINING = 2.minutes
    }
}

/** A show or film the user added to "Mes favoris" (stored on the device). */
data class Favorite(
    val productSlug: String,
    val title: String,
    val kind: TileKind,
    val addedAt: Instant,
    val landscapeImageUrl: String? = null,
    val posterImageUrl: String? = null,
)
