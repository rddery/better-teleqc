package ca.betterteleqc.tv.core.testing

import ca.betterteleqc.tv.core.model.Airing
import ca.betterteleqc.tv.core.model.Artwork
import ca.betterteleqc.tv.core.model.AspectRatio
import ca.betterteleqc.tv.core.model.Banner
import ca.betterteleqc.tv.core.model.BrowseContent
import ca.betterteleqc.tv.core.model.Credit
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.HomeContent
import ca.betterteleqc.tv.core.model.Image
import ca.betterteleqc.tv.core.model.LiveChannel
import ca.betterteleqc.tv.core.model.LiveSchedule
import ca.betterteleqc.tv.core.model.Product
import ca.betterteleqc.tv.core.model.ProductInfo
import ca.betterteleqc.tv.core.model.ProductKind
import ca.betterteleqc.tv.core.model.Rail
import ca.betterteleqc.tv.core.model.RailStyle
import ca.betterteleqc.tv.core.model.Season
import ca.betterteleqc.tv.core.model.ShowcaseContent
import ca.betterteleqc.tv.core.model.ShowcaseTab
import ca.betterteleqc.tv.core.model.Tile
import ca.betterteleqc.tv.core.model.TileKind
import ca.betterteleqc.tv.core.model.TilePage
import ca.betterteleqc.tv.core.model.VideoRef
import ca.betterteleqc.tv.core.model.toPlayable
import java.time.Instant
import kotlin.time.Duration.Companion.minutes

/**
 * Domain objects for screen and ViewModel tests, shaped like the real feeds (French titles, every image ratio,
 * see-all links, a featured banner). Image URLs are fake; use [FakeImagesRule] so they draw as colours.
 * Literal sizes, counts and durations are the point here, one builder per screen feed.
 */
@Suppress("MagicNumber", "TooManyFunctions")
object SampleData {
    val Now: Instant = Instant.parse("2026-12-09T20:00:00Z")

    fun artwork(id: String): Artwork =
        Artwork(
            renditions =
                AspectRatio.entries.associateWith { ratio ->
                    listOf(Image("https://img.test/$id/${ratio.key}.jpg", ratio.width * 100, ratio.height * 100))
                },
            square = "https://img.test/$id/square.jpg",
        )

    fun tile(
        id: String,
        title: String = "Émission $id",
        kind: TileKind = TileKind.Series,
        destination: Destination = Destination.Product(id),
        subtitle: String? = null,
        progress: Float? = null,
        badge: String? = null,
        video: VideoRef? = null,
    ): Tile =
        Tile(
            id = id,
            kind = kind,
            title = title,
            destination = destination,
            subtitle = subtitle,
            summary = "Résumé de $title.",
            artwork = artwork(id),
            productSlug = (destination as? Destination.Product)?.slug,
            progress = progress,
            badge = badge,
            video = video,
        )

    fun tiles(
        prefix: String,
        count: Int,
        kind: TileKind = TileKind.Series,
    ): List<Tile> =
        (1..count).map {
            tile("$prefix-$it", title = "${prefix.replaceFirstChar(Char::uppercase)} $it", kind = kind)
        }

    fun rail(
        id: String,
        title: String,
        style: RailStyle = RailStyle.LandscapeMedium,
        count: Int = 8,
        seeAll: Boolean = false,
        header: Banner? = null,
    ): Rail =
        Rail(
            id = id,
            title = title,
            style = style,
            tiles = tiles(id, count),
            header = header,
            seeAll = if (seeAll) Destination.ProductSet(id) else null,
        )

    fun episode(
        season: Int,
        number: Int,
        productSlug: String = "epique",
    ): Tile =
        Tile(
            id = "$productSlug-s$season-e$number",
            kind = TileKind.Video,
            title = "Épisode $number",
            destination = Destination.Product(productSlug),
            subtitle = "Saison $season · Épisode $number",
            summary = "Ce qui arrive dans l'épisode $number.",
            artwork = artwork("$productSlug-$season-$number"),
            video = VideoRef("ref:$productSlug-$season-$number"),
            productSlug = productSlug,
            seasonNumber = season,
            episodeNumber = number,
            duration = 44.minutes,
        ).playing()

    /** The tile, opening the player with everything it carries (as the data layer builds playable tiles). */
    fun Tile.playing(): Tile = copy(destination = Destination.Play(checkNotNull(toPlayable()) { "no video on $id" }))

    fun episodes(
        season: Int,
        count: Int = 6,
        productSlug: String = "epique",
    ): List<Tile> = (1..count).map { episode(season, it, productSlug) }

    fun home(): HomeContent =
        HomeContent(
            hero = (1..3).map { tile("vedette-$it", title = "En vedette $it") },
            rails =
                listOf(
                    Rail(
                        id = RailStyle.ContinueWatching.name,
                        title = "Continuer à regarder",
                        style = RailStyle.ContinueWatching,
                        tiles =
                            listOf(
                                episode(1, 3).copy(progress = 0.4f),
                                episode(2, 1, "belle-et-bum").copy(progress = 0.1f),
                            ),
                    ),
                    rail("cine-cadeau", "Ciné-cadeau", RailStyle.Posters, seeAll = true),
                    rail("incontournables", "Films incontournables", RailStyle.LandscapeLarge, count = 5),
                    rail(
                        "a-la-une",
                        "À la une",
                        RailStyle.Featured,
                        count = 4,
                        header = Banner("Le temps des fêtes", "Nos émissions pour décembre.", artwork("fetes"), "Voir"),
                    ),
                    rail("personnages", "Les personnages", RailStyle.Characters, count = 6),
                    rail("parcourir", "Parcourir", RailStyle.Sections, count = 5),
                ),
        )

    fun browse(): BrowseContent =
        BrowseContent(
            rails =
                listOf(
                    rail("sections", "Sections", RailStyle.Sections, count = 6),
                    rail("collections", "Collections", RailStyle.Sections, count = 6),
                ),
        )

    fun showcase(slug: String = "jeunesse"): ShowcaseContent =
        ShowcaseContent(
            slug = slug,
            banner = Banner("Jeunesse", "Les émissions pour les jeunes.", artwork("banner-$slug"), null),
            tabs =
                listOf(
                    ShowcaseTab("En vedette", slug, isFeatured = true),
                    ShowcaseTab("5 ans et moins", "$slug-5-ans", isFeatured = false),
                    ShowcaseTab("6 à 12 ans", "$slug-6-12", isFeatured = false),
                ),
            rails =
                listOf(
                    rail("$slug-nouveautes", "Les nouveautés", RailStyle.LandscapeLarge, seeAll = true),
                    rail("$slug-personnages", "Les personnages", RailStyle.Characters),
                    rail("$slug-populaires", "Les plus populaires", RailStyle.Posters),
                ),
        )

    fun series(slug: String = "epique"): Product =
        Product(
            slug = slug,
            kind = ProductKind.Series,
            title = "Épique",
            summary = "Une série d'aventure pour toute la famille.",
            hero =
                episode(1, 1, slug).copy(playLabel = "Regarder S1 Épisode 1"),
            info =
                ProductInfo(
                    credits = listOf(Credit("Réalisation", "Brian Desgagné"), Credit("Avec", "Julie Le Breton")),
                    genres = listOf("Aventure", "Famille"),
                    rating = "G",
                    productionYear = 2025,
                    hasDescribedVideo = true,
                ),
            seasons = listOf(Season(1, "Saison 1"), Season(2, "Saison 2")),
            recommendations = rail("recommandations-$slug", "Vous aimerez aussi", RailStyle.LandscapeMedium, count = 6),
        )

    fun movie(slug: String = "le-film"): Product =
        Product(
            slug = slug,
            kind = ProductKind.Movie,
            title = "Le film",
            summary = "Un long métrage québécois.",
            hero =
                tile(slug, title = "Le film", kind = TileKind.Movie, video = VideoRef("ref:$slug"))
                    .copy(duration = 98.minutes)
                    .playing(),
            info = ProductInfo(emptyList(), listOf("Drame"), "13+", 2024, hasDescribedVideo = false),
            seasons = emptyList(),
            recommendations = null,
        )

    fun tilePage(
        slug: String,
        page: Int,
        size: Int = 20,
        nextUrl: String? = null,
    ): TilePage =
        TilePage(
            title = "Collection $slug",
            tiles = (1..size).map { tile("$slug-p$page-$it", title = "Titre ${(page - 1) * size + it}") },
            nextUrl = nextUrl,
        )

    fun liveSchedule(channel: LiveChannel = LiveChannel.TeleQuebec): LiveSchedule =
        LiveSchedule(
            channel = channel,
            video = VideoRef("ref:live-${channel.scheduleSlug}"),
            now = Airing("Le téléjournal", "Édition du soir", Now, null, null, null, null),
            next = Airing("Ciné-club", null, Now.plusSeconds(SECONDS_PER_HOUR), "cine-club", null, null, null),
        )

    private const val SECONDS_PER_HOUR = 3_600L
}
