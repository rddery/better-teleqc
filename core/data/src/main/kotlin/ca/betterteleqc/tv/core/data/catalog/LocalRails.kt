package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.Artwork
import ca.betterteleqc.tv.core.model.AspectRatio
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.Favorite
import ca.betterteleqc.tv.core.model.Image
import ca.betterteleqc.tv.core.model.PlaybackProgress
import ca.betterteleqc.tv.core.model.Rail
import ca.betterteleqc.tv.core.model.RailStyle
import ca.betterteleqc.tv.core.model.Tile
import ca.betterteleqc.tv.core.model.TileKind

/**
 * Fills the local placeholders planned where the CMS puts its logged-in blocks; a local rail with nothing in it
 * is removed rather than shown empty.
 */
internal fun List<Rail>.fillLocalRails(
    progress: List<PlaybackProgress>,
    favorites: List<Favorite>,
): List<Rail> =
    mapNotNull { rail ->
        when (rail.style) {
            RailStyle.ContinueWatching -> rail.copy(tiles = progress.map { it.toTile() })
            RailStyle.Favorites -> rail.copy(tiles = favorites.map { it.toTile() })
            else -> rail
        }.takeIf { it.tiles.isNotEmpty() }
    }

/**
 * Images saved with local items are CMS renditions chosen when saving: 496×279 landscape and 315×473 poster,
 * two sizes every show and film has.
 */
internal object LocalImageSize {
    val Landscape = 496 to 279
    val Poster = 315 to 473
}

internal fun PlaybackProgress.toTile(): Tile =
    Tile(
        id = video.videoId,
        kind = TileKind.Video,
        title = title,
        destination = Destination.Play(video),
        subtitle = subtitle,
        artwork = artworkOf(landscape = imageUrl, poster = null),
        video = video,
        productSlug = productSlug,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        duration = duration,
        progress = fraction,
    )

internal fun Favorite.toTile(): Tile =
    Tile(
        id = productSlug,
        kind = kind,
        title = title,
        destination = Destination.Product(productSlug),
        artwork = artworkOf(landscape = landscapeImageUrl, poster = posterImageUrl),
        productSlug = productSlug,
    )

private fun artworkOf(
    landscape: String?,
    poster: String?,
): Artwork {
    val renditions =
        buildMap {
            landscape?.let {
                put(
                    AspectRatio.Landscape,
                    listOf(Image(it, LocalImageSize.Landscape.first, LocalImageSize.Landscape.second)),
                )
            }
            poster?.let {
                put(
                    AspectRatio.Poster,
                    listOf(Image(it, LocalImageSize.Poster.first, LocalImageSize.Poster.second)),
                )
            }
        }
    return Artwork(renditions = renditions)
}
