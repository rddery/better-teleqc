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

/** Titles of the on-device rails, as the official app names its logged-in ones. */
internal const val CONTINUE_WATCHING_TITLE = "Continuer à regarder"
internal const val FAVORITES_TITLE = "Mes favoris"

/**
 * The on-device rails shown at the top of Home: Continue watching, then Favourites. They are owned by the app,
 * not placed by the CMS (whose personal blocks need a login), so they stay one press away and survive any CMS
 * layout change. A rail with nothing in it is left out rather than shown empty.
 */
internal fun localRails(
    progress: List<PlaybackProgress>,
    favorites: List<Favorite>,
): List<Rail> =
    listOfNotNull(
        localRail(RailStyle.ContinueWatching, CONTINUE_WATCHING_TITLE, progress.map { it.toTile() }),
        localRail(RailStyle.Favorites, FAVORITES_TITLE, favorites.map { it.toTile() }),
    )

private fun localRail(
    style: RailStyle,
    title: String,
    tiles: List<Tile>,
): Rail? = if (tiles.isEmpty()) null else Rail(id = style.name, title = title, style = style, tiles = tiles)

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
        destination = Destination.Play(toPlayable()),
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
