package ca.betterteleqc.tv.core.model

import java.time.Instant

/** The two linear channels; [scheduleSlug] is the `schedule/{slug}` route. */
enum class LiveChannel(
    val scheduleSlug: String,
    val displayName: String,
) {
    TeleQuebec("telequebec", "Télé-Québec"),
    Jeunesse("jeunesse", "Télé-Québec jeunesse"),
}

/** A programme in the live schedule. */
data class Airing(
    val title: String,
    val episodeTitle: String?,
    val startsAt: Instant?,
    val productSlug: String?,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val ratingIconUrl: String?,
)

/** What a channel plays now and next, and its Brightcove live stream. */
data class LiveSchedule(
    val channel: LiveChannel,
    val video: VideoRef,
    val now: Airing,
    val next: Airing?,
)
