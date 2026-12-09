package ca.betterteleqc.tv.core.model

import kotlin.time.Duration

/** A Brightcove video as the CMS references it: `ref:<id>` or a numeric id, plus the SSAI ad configuration. */
data class VideoRef(
    val videoId: String,
    val adConfigId: String? = null,
)

/** Where selecting a tile goes. */
sealed interface Destination {
    /** Show or film page (`root_product_slug`). */
    data class Product(
        val slug: String,
    ) : Destination

    /** Straight to the player (trailers, editorial clips, episodes, films, "Continuer à regarder"). */
    data class Play(
        val playable: Playable,
    ) : Destination {
        val video: VideoRef get() = playable.video
    }

    /** Grid of a curated collection (`collection.slug`). */
    data class ProductSet(
        val slug: String,
    ) : Destination

    /** Section page such as Jeunesse or Films (`section.slug`). */
    data class Showcase(
        val slug: String,
    ) : Destination
}

enum class TileKind { Series, Movie, Video, Collection, Section }

/**
 * Everything the player needs besides the stream: what to show over the video ([title], [subtitle]), what to
 * save for "Continuer à regarder" (show, episode numbers, [imageUrl], [duration]) and how to find the next
 * episode ([playNext], else the show's next episode by number).
 */
data class Playable(
    val video: VideoRef,
    val title: String,
    val subtitle: String? = null,
    val productSlug: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    /** Landscape image saved with progress, [PLAYABLE_IMAGE_WIDTH_PX] wide. */
    val imageUrl: String? = null,
    val duration: Duration? = null,
    val playNext: PlayNext? = null,
) {
    companion object {
        /** Width of [imageUrl]: a rendition every show and film offers (496×279). */
        const val PLAYABLE_IMAGE_WIDTH_PX = 496
    }
}

/** The tile as something to play, or null when it has no video. */
fun Tile.toPlayable(): Playable? =
    (video ?: (destination as? Destination.Play)?.video)?.let { ref ->
        Playable(
            video = ref,
            title = title,
            subtitle = subtitle,
            productSlug = productSlug,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            imageUrl = artwork.url(AspectRatio.Landscape, Playable.PLAYABLE_IMAGE_WIDTH_PX),
            duration = duration,
            playNext = playNext,
        )
    }

/** "Play next" hand-off at the end of an episode: show the overlay at [showAt] and load [feedUrl]. */
data class PlayNext(
    val feedUrl: String,
    val showAt: Duration?,
)

/** Any card on any rail, grid, search result or episode list. */
data class Tile(
    val id: String,
    val kind: TileKind,
    val title: String,
    val destination: Destination,
    val summary: String? = null,
    /** Line under the title: "Bande-annonce", the episode title, "S2 Épisode 3"… */
    val subtitle: String? = null,
    val artwork: Artwork = Artwork.None,
    /** Set when the tile can be played directly (films, episodes, clips) even if it opens a product page. */
    val video: VideoRef? = null,
    val productSlug: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val seasonCount: Int? = null,
    val duration: Duration? = null,
    val genres: List<String> = emptyList(),
    val ratingIconUrl: String? = null,
    val subtitlesIconUrl: String? = null,
    /** Short marketing label from the CMS ("Nouveau", "Dernière chance"…). */
    val badge: String? = null,
    /** Button text on hero tiles ("Regarder S19 Épisode 13"). */
    val playLabel: String? = null,
    /** Character tiles have a border colour (`#7A59DA`). */
    val accentColor: String? = null,
    val playNext: PlayNext? = null,
    val trailerFeedUrl: String? = null,
    /** Watched fraction (0–1) on "Continuer à regarder" tiles. */
    val progress: Float? = null,
)

/** How a rail is drawn, from the CMS `preset_name`. */
enum class RailStyle {
    Posters,
    LandscapeLarge,
    LandscapeMedium,
    Editorial,
    Sections,
    Characters,

    /** A banner (header) above a grid of tiles: `strip_featured_landscape_large_banner` + `_grid`. */
    Featured,

    /** Local: replaces the logged-in "recently viewed" block. */
    ContinueWatching,

    /** Local: replaces the logged-in "favorites" block. */
    Favorites,
}

/** A wide header: on top of a [RailStyle.Featured] rail, or across the top of a section page. */
data class Banner(
    val title: String,
    val summary: String?,
    val artwork: Artwork,
    val actionLabel: String?,
)

/** "Présenté par" / "En partenariat avec" + the partner's logo, in the widths the CMS offers (smallest first). */
data class Sponsor(
    val label: String,
    val logos: List<Image>,
)

data class Rail(
    val id: String,
    val title: String,
    val style: RailStyle,
    val tiles: List<Tile>,
    val header: Banner? = null,
    val sponsor: Sponsor? = null,
    /** "Voir tout": the CMS ends some rails with an untitled collection card that opens the full grid. */
    val seeAll: Destination.ProductSet? = null,
)

/** Home: the hero carousel then the rails, in CMS order. */
data class HomeContent(
    val hero: List<Tile>,
    val rails: List<Rail>,
)

/** "Parcourir": rails of sections and collections. */
data class BrowseContent(
    val rails: List<Rail>,
)

/** Tab across the top of a section page; the featured tab is the section itself. */
data class ShowcaseTab(
    val title: String,
    val slug: String,
    val isFeatured: Boolean,
)

data class ShowcaseContent(
    val slug: String,
    val banner: Banner?,
    val tabs: List<ShowcaseTab>,
    val rails: List<Rail>,
)

/** One page of a collection grid. [nextUrl] is the CMS `next` link (absent on the last page). */
data class TilePage(
    val title: String,
    val tiles: List<Tile>,
    val nextUrl: String?,
)

enum class ProductKind { Series, Movie }

/** One labelled line of the credits ("Réalisation", "Brian Desgagné"). */
data class Credit(
    val label: String,
    val value: String,
)

data class ProductInfo(
    val credits: List<Credit>,
    val genres: List<String>,
    val rating: String?,
    val productionYear: Int?,
    val hasDescribedVideo: Boolean,
)

data class Season(
    val number: Int,
    val title: String,
)

/**
 * A show or film page. For a film, [hero] is the playable video; for a series it is the next episode to watch
 * that the CMS suggests. [seasons] is empty for films.
 */
data class Product(
    val slug: String,
    val kind: ProductKind,
    val title: String,
    val summary: String?,
    val hero: Tile,
    val info: ProductInfo,
    val seasons: List<Season>,
    val recommendations: Rail?,
)
