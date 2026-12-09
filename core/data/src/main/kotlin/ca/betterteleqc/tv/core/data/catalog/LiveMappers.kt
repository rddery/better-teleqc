package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.Airing
import ca.betterteleqc.tv.core.model.LiveChannel
import ca.betterteleqc.tv.core.model.LiveSchedule
import ca.betterteleqc.tv.core.model.VideoRef
import ca.betterteleqc.tv.core.network.applicaster.EntryDto
import ca.betterteleqc.tv.core.network.applicaster.EntryExtensionsDto
import ca.betterteleqc.tv.core.network.applicaster.FeedDto
import java.time.Instant
import java.time.format.DateTimeParseException

/** `schedule/{channel}` returns one live entry with now/next. Null if it has no stream id. */
internal fun FeedDto<EntryDto>.toLiveSchedule(channel: LiveChannel): LiveSchedule? {
    val live =
        entry.firstOrNull {
            it.extensions.brightcove
                ?.videoId
                .clean() != null
        } ?: return null
    val ext = live.extensions
    return LiveSchedule(
        channel = channel,
        video =
            VideoRef(
                ext.brightcove
                    ?.videoId
                    .clean()
                    .orEmpty(),
            ),
        now = ext.now(fallbackTitle = live.title.clean() ?: channel.displayName),
        next = ext.next(),
    )
}

private fun EntryExtensionsDto.now(fallbackTitle: String) =
    Airing(
        title = contentTitle.clean() ?: fallbackTitle,
        episodeTitle = episodeTitle.clean(),
        startsAt = startsAt.toInstantOrNull(),
        productSlug = rootProductSlug.clean(),
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        ratingIconUrl = ratingIconUrl.clean(),
    )

private fun EntryExtensionsDto.next() =
    upNextContentTitle.clean()?.let { title ->
        Airing(
            title = title,
            episodeTitle = upNextEpisodeTitle.clean(),
            startsAt = upNextStartsAt.toInstantOrNull(),
            productSlug = upNextRootProductSlug.clean(),
            seasonNumber = upNextSeasonNumber,
            episodeNumber = upNextEpisodeNumber,
            ratingIconUrl = upNextRatingIconUrl.clean(),
        )
    }

private fun String?.toInstantOrNull(): Instant? =
    this?.let {
        try {
            Instant.parse(it)
        } catch (ignored: DateTimeParseException) {
            null
        }
    }
