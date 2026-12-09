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
    /** Plays it again from where it was left (the player reads the saved position). */
    fun toPlayable(): Playable =
        Playable(
            video = video,
            title = title,
            subtitle = subtitle,
            productSlug = productSlug,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            imageUrl = imageUrl,
            duration = duration.takeIf { it.isPositive() },
        )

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

/** Highest video quality to stream: [Auto] lets the player adapt, the caps save bandwidth on slow Wi-Fi. */
enum class QualityCap(
    val maxHeight: Int?,
) {
    Auto(null),
    Max720p(HD_HEIGHT),
    Max480p(SD_HEIGHT),
}

private const val HD_HEIGHT = 720
private const val SD_HEIGHT = 480

/** Playback defaults (Réglages → Lecture), stored on the device; the player's track picker updates them too. */
data class PlaybackPreferences(
    val subtitlesEnabled: Boolean = false,
    /** Preferred subtitle and audio language (ISO 639-1). */
    val language: String = "fr",
    /** Prefer the described video ("Vidéodescription") audio track when there is one. */
    val describedVideo: Boolean = false,
    val quality: QualityCap = QualityCap.Auto,
    /** Start the next episode at the end of the credits countdown. */
    val autoplayNext: Boolean = true,
)
