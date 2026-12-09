package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.PlayNext
import ca.betterteleqc.tv.core.model.Playable
import ca.betterteleqc.tv.core.model.Tile
import ca.betterteleqc.tv.core.model.TileKind
import ca.betterteleqc.tv.core.model.VideoRef
import ca.betterteleqc.tv.core.model.toPlayable
import ca.betterteleqc.tv.core.network.applicaster.ChapterMarkersDto
import ca.betterteleqc.tv.core.network.applicaster.EntryDto
import ca.betterteleqc.tv.core.network.applicaster.EntryExtensionsDto
import ca.betterteleqc.tv.core.network.applicaster.FeedDto
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal fun FeedDto<EntryDto>.toTiles(): List<Tile> = entry.mapNotNull { it.toTile() }

internal fun EntryDto.toTile(): Tile? {
    val ext = extensions
    val title = ext.title.clean() ?: title.clean()
    val route = route()
    if (title == null || route == null) return null
    val video = ext.video()
    val tile =
        Tile(
            id = id.clean() ?: video?.videoId ?: ext.rootProductSlug.clean() ?: ext.slug.clean() ?: title,
            kind = route.first,
            title = title,
            destination = route.second,
            summary = summary.clean(),
            subtitle = ext.secondaryTitle.clean() ?: ext.episodeTitle.clean(),
            artwork = mediaGroup.toArtwork(),
            video = video,
            productSlug = ext.rootProductSlug.clean(),
            seasonNumber = ext.seasonNumber,
            episodeNumber = ext.episodeNumber,
            seasonCount = ext.seasonCount,
            duration = ext.duration?.takeIf { it > 0 }?.seconds,
            genres = ext.genres.mapNotNull { it.clean() },
            ratingIconUrl = ext.ratingIconUrl.clean(),
            subtitlesIconUrl = ext.subtitleIconUrl.clean(),
            badge = ext.promotionalLabel.clean() ?: ext.additionalLabel.clean(),
            playLabel = ext.playLabel.clean(),
            accentColor = ext.borderColor.clean(),
            playNext = ext.playNext(),
            trailerFeedUrl = ext.trailerFeedUrl.clean(),
        )
    return tile.withPlayable()
}

/** A playable tile carries what the player shows and saves (title, episode, image, next episode). */
private fun Tile.withPlayable(): Tile {
    val play = destination as? Destination.Play ?: return this
    return copy(destination = Destination.Play(toPlayable() ?: play.playable))
}

/** Kind and destination by CMS type; null when the type is unknown or its navigation key is missing. */
private fun EntryDto.route(): Pair<TileKind, Destination>? {
    val product = extensions.rootProductSlug.clean()?.let(Destination::Product)
    val play = extensions.video()?.let { Destination.Play(Playable(it, title = title.orEmpty())) }
    val slug = extensions.slug.clean()
    val route =
        when (type?.value) {
            EntryType.SERIES -> TileKind.Series to product
            // A film opens its page; without one it still plays. A clip plays; without an id it opens its show.
            EntryType.MOVIE -> TileKind.Movie to (product ?: play)
            EntryType.VIDEO -> TileKind.Video to (play ?: product)
            EntryType.COLLECTION -> TileKind.Collection to slug?.let(Destination::ProductSet)
            EntryType.SECTION -> TileKind.Section to slug?.let(Destination::Showcase)
            else -> null
        }
    val destination = route?.second ?: return null
    return route.first to destination
}

private fun EntryExtensionsDto.video(): VideoRef? =
    brightcove?.videoId.clean()?.let {
        VideoRef(it, brightcove?.adConfigId.clean())
    }

/** The `play_next` chapter tells when to show the "next episode" overlay. */
private fun EntryExtensionsDto.playNext(): PlayNext? =
    playNextFeedUrl.clean()?.let {
        PlayNext(feedUrl = it, showAt = chapterMarkers.playNextStart())
    }

private fun ChapterMarkersDto?.playNextStart(): Duration? =
    this
        ?.chapters
        ?.firstOrNull { chapter -> chapter.id == "play_next" || chapter.actions.any { it.type == "show_play_next" } }
        ?.startTime
        ?.let(::parseClockTime)

private val ClockParts = 2..3
private const val SECONDS_PER_UNIT = 60L

/** `MM:SS` or `H:MM:SS`, as in chapter markers; null if malformed. */
internal fun parseClockTime(value: String): Duration? {
    val parts = value.trim().split(':').map { it.toLongOrNull() }
    if (parts.size !in ClockParts || parts.any { it == null || it < 0 }) return null
    return parts.filterNotNull().fold(0L) { total, part -> total * SECONDS_PER_UNIT + part }.seconds
}
