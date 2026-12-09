package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.AspectRatio
import ca.betterteleqc.tv.core.model.Credit
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.LiveChannel
import ca.betterteleqc.tv.core.model.ProductKind
import ca.betterteleqc.tv.core.model.RailStyle
import ca.betterteleqc.tv.core.model.TileKind
import ca.betterteleqc.tv.core.model.VideoRef
import ca.betterteleqc.tv.core.model.toPlayable
import ca.betterteleqc.tv.core.network.TeleQcJson
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterParser
import ca.betterteleqc.tv.core.network.applicaster.EntryDto
import ca.betterteleqc.tv.core.network.applicaster.EntryExtensionsDto
import ca.betterteleqc.tv.core.network.applicaster.FeedDto
import ca.betterteleqc.tv.core.network.applicaster.TypeDto
import ca.betterteleqc.tv.core.testing.FIXTURES
import ca.betterteleqc.tv.core.testing.fixture
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File
import java.time.Instant
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class ApplicasterMappersTest {
    private val parser = ApplicasterParser(TeleQcJson)

    private fun feed(path: String): FeedDto<EntryDto> = parser.feed(fixture(path))

    @Test
    fun `every captured content feed maps without losing navigable entries`() {
        val dir =
            checkNotNull(
                File(checkNotNull(javaClass.classLoader?.getResource("$FIXTURES/tv/blocks")).toURI()).parentFile,
            )
        val feeds =
            dir
                .walkTopDown()
                .filter { it.extension == "json" && it.name != "capture-manifest.json" }
                .map { "tv/" + it.relativeTo(dir).invariantSeparatorsPath }
                .filterNot {
                    it.removePrefix("tv/") in
                        setOf("home.json", "parcourir.json", "showcase.json", "product-informations.json")
                }.toList()
        assertThat(feeds).hasSize(28)
        feeds.forEach { path ->
            val dto = feed(path)
            val tiles = dto.toTiles()
            // Seasons and tabs are not tiles; banners (no slug) and "Voir tout" links (no title) are not cards.
            val navigable =
                dto.entry.count {
                    it.type?.value !in setOf(EntryType.SEASON, EntryType.TAB, EntryType.FEATURED_TAB) &&
                        !(
                            it.type?.value in setOf(EntryType.COLLECTION, EntryType.SECTION) &&
                                (it.title.isNullOrBlank() || it.extensions.slug.isNullOrBlank())
                        )
                }
            assertWithMessage(path).that(tiles.size).isEqualTo(navigable)
            tiles.forEach { assertWithMessage(path).that(it.title).isNotEmpty() }
        }
    }

    @Test
    fun `film card opens its product page and can be played directly`() {
        val tile = feed("tv/blocks/home-350.json").toTiles().first()

        assertThat(tile.kind).isEqualTo(TileKind.Movie)
        assertThat(tile.title).isEqualTo("Le petit prince")
        assertThat(tile.destination).isEqualTo(Destination.Product("le-petit-prince"))
        assertThat(tile.video).isEqualTo(VideoRef("ref:100409775", "ff956be5-e11d-40d7-adf1-08df7cb81b12"))
        assertThat(
            tile.artwork.renditions[AspectRatio.Landscape]!!.map {
                it.width
            },
        ).containsExactly(400, 496, 702, 818, 1920).inOrder()
        assertThat(tile.artwork.renditions[AspectRatio.Poster]!!.map { it.width }).containsExactly(315, 390).inOrder()
        assertThat(
            tile.artwork.renditions[AspectRatio.Wide]!!
                .single()
                .height,
        ).isEqualTo(768)
        assertThat(tile.artwork.brandLogo).endsWith("/brands/jeunesse.png")
    }

    @Test
    fun `untitled collection ending a rail becomes its see-all link, not a card`() {
        val rail = feed("tv/blocks/showcase-70.json").toRail("x", RailStyle.Posters)!!

        assertThat(rail.tiles.map { it.kind }).doesNotContain(TileKind.Collection)
        assertThat(rail.tiles).hasSize(3)
        assertThat(rail.seeAll).isEqualTo(Destination.ProductSet("les-plus-populaires-jeunesse"))
        assertThat(feed("tv/blocks/showcase-104.json").toRail("x", RailStyle.Characters)!!.seeAll).isNull()
    }

    @Test
    fun `titled collection card opens its grid`() {
        val collection =
            EntryDto(
                id = "9",
                title = "Succès québécois",
                type = TypeDto(EntryType.COLLECTION),
                extensions = EntryExtensionsDto(slug = "succes-quebecois"),
            )

        assertThat(collection.toTile()!!.destination).isEqualTo(Destination.ProductSet("succes-quebecois"))
        assertThat(collection.toTile()!!.kind).isEqualTo(TileKind.Collection)
    }

    @Test
    fun `editorial clip plays directly and keeps its secondary title`() {
        val clip = feed("tv/blocks/home-390.json").toTiles().first()

        assertThat(clip.kind).isEqualTo(TileKind.Video)
        assertThat(
            (clip.destination as Destination.Play).video,
        ).isEqualTo(VideoRef("ref:100933370", "ff956be5-e11d-40d7-adf1-08df7cb81b12"))
        assertThat((clip.destination as Destination.Play).playable).isEqualTo(clip.toPlayable())
        assertThat(clip.subtitle).isEqualTo("Bande-annonce")
        assertThat(clip.productSlug).isNull()
    }

    @Test
    fun `character tile keeps its unsized image and border colour`() {
        val hero = feed("tv/blocks/showcase-104.json").toTiles().first()

        assertThat(hero.accentColor).isEqualTo("#7A59DA")
        assertThat(hero.artwork.square).isNotNull()
        assertThat(hero.destination).isEqualTo(Destination.Product("les-aventures-de-ladybug-et-chat-noir"))
    }

    @Test
    fun `episodes carry duration, numbers and the play-next hand-off`() {
        val episode = feed("tv/product-season-1-episodes.json").toTiles().first()

        assertThat(episode.title).startsWith("Épisode 1 – La compétition est lancée")
        assertThat(episode.seasonNumber).isEqualTo(1)
        assertThat(episode.episodeNumber).isEqualTo(1)
        assertThat(episode.duration).isEqualTo(2695.seconds)
        assertThat(
            (episode.destination as Destination.Play).video,
        ).isEqualTo(VideoRef("ref:100771740", "ff956be5-e11d-40d7-adf1-08df7cb81b12"))
        assertThat((episode.destination as Destination.Play).playable).isEqualTo(episode.toPlayable())
        assertThat(episode.playNext!!.feedUrl).endsWith("/tv/vod-play-next/18229")
        assertThat(episode.playNext!!.showAt).isEqualTo(44.minutes + 50.seconds)
        assertThat(episode.subtitlesIconUrl).endsWith("subtitle.svg")
    }

    @Test
    fun `hero uses the display title override and play label`() {
        val hero = feed("tv/home-promotional-banner.json").toTiles()

        assertThat(hero.map { it.title })
            .containsExactly(
                "La guerre des tuques",
                "Curieux Bégin des Fêtes",
                "Coucou Passe-Partout, le spectacle",
                "Le super Noël de Ti-Guili",
            ).inOrder()
        assertThat(hero[1].playLabel).isEqualTo("Regarder S19 Épisode 13")
        assertThat(hero[1].seasonNumber).isEqualTo(19)
        assertThat(hero[0].trailerFeedUrl).endsWith("/tv/trailers/32889")
    }

    @Test
    fun `sections and search results map to their destinations`() {
        assertThat(feed("tv/blocks/parcourir-92.json").toTiles().map { it.destination })
            .containsExactly(
                Destination.Showcase("jeunesse"),
                Destination.Showcase("films"),
                Destination.Showcase("documentaires"),
                Destination.Showcase("series"),
            ).inOrder()
        assertThat(feed("tv/search.json").toTiles().map { it.kind })
            .containsExactly(TileKind.Series, TileKind.Movie, TileKind.Movie, TileKind.Series)
            .inOrder()
    }

    @Test
    fun `unknown type, missing slug or video and blank title are skipped`() {
        fun entry(
            type: String?,
            title: String? = "Titre",
            ext: EntryExtensionsDto = EntryExtensionsDto(),
        ) = EntryDto(id = "1", title = title, type = TypeDto(type), extensions = ext)

        assertThat(entry("quiz").toTile()).isNull()
        assertThat(entry(null).toTile()).isNull()
        assertThat(entry(EntryType.SERIES).toTile()).isNull()
        assertThat(entry(EntryType.VIDEO).toTile()).isNull()
        assertThat(entry(EntryType.SECTION, ext = EntryExtensionsDto(slug = "  ")).toTile()).isNull()
        assertThat(
            entry(EntryType.SERIES, title = "  ", ext = EntryExtensionsDto(rootProductSlug = "x")).toTile(),
        ).isNull()
        // A film without a product page still plays; a video without an id still opens its show.
        assertThat(
            (
                entry(EntryType.MOVIE, ext = EntryExtensionsDto(brightcove = brightcove("v1"))).toTile()!!.destination
                    as Destination.Play
            ).video,
        ).isEqualTo(VideoRef("v1"))
        assertThat(entry(EntryType.VIDEO, ext = EntryExtensionsDto(rootProductSlug = "show")).toTile()!!.destination)
            .isEqualTo(Destination.Product("show"))
    }

    private fun brightcove(id: String) =
        ca.betterteleqc.tv.core.network.applicaster
            .BrightcoveRefDto(videoId = id)

    @Test
    fun `preset names map to rail styles`() {
        assertThat(railStyleOf("strip_portrait")).isEqualTo(RailStyle.Posters)
        assertThat(railStyleOf("strip_portrait_section")).isEqualTo(RailStyle.Posters)
        assertThat(railStyleOf("strip_landscape_large_section")).isEqualTo(RailStyle.LandscapeLarge)
        assertThat(railStyleOf("strip_landscape_medium")).isEqualTo(RailStyle.LandscapeMedium)
        assertThat(railStyleOf("editorial_strip")).isEqualTo(RailStyle.Editorial)
        assertThat(railStyleOf("showcases_strip")).isEqualTo(RailStyle.Sections)
        assertThat(railStyleOf("showcase_and_product_set_strip")).isEqualTo(RailStyle.Sections)
        assertThat(railStyleOf("characters_strip_section")).isEqualTo(RailStyle.Characters)
        assertThat(railStyleOf("strip_featured_landscape_large_banner_section")).isEqualTo(RailStyle.Featured)
        assertThat(railStyleOf("strip_featured_landscape_large_grid_section")).isEqualTo(RailStyle.Featured)
        assertThat(railStyleOf("user_viewed_products_strip")).isNull()
        assertThat(railStyleOf("user_favorite_products_strip_section")).isNull()
        assertThat(railStyleOf("promotional_cta")).isNull()
        assertThat(railStyleOf("brand_new_preset")).isEqualTo(RailStyle.LandscapeMedium)
        assertThat(railStyleOf(null)).isEqualTo(RailStyle.LandscapeMedium)
    }

    @Test
    fun `rail keeps the sponsor label and logos, smallest first`() {
        val rail = feed("tv/blocks/home-353.json").toRail("fallback", RailStyle.LandscapeLarge)!!

        assertThat(rail.id).isEqualTo("/pages/747/blocks/353")
        assertThat(rail.title).isEqualTo("Films incontournables")
        assertThat(rail.sponsor!!.label).isEqualTo("Présenté par")
        assertThat(rail.sponsor!!.logos.map { it.width }).containsExactly(390, 1242, 1920).inOrder()
    }

    @Test
    fun `empty feed gives no rail, untitled feed an empty title`() {
        assertThat(feed("tv/blocks/home-379.json").toRail("x", RailStyle.LandscapeMedium)).isNull()
        val untitled =
            feed(
                "tv/blocks/home-363.json",
            ).copy(title = "  ", id = null).toRail("fallback", RailStyle.Posters)!!
        assertThat(untitled.title).isEmpty()
        assertThat(untitled.id).isEqualTo("fallback")
        assertThat(untitled.sponsor!!.label).isEqualTo("En partenariat avec")
        assertThat(untitled.copy(sponsor = null).sponsor).isNull()
    }

    @Test
    fun `featured banner becomes the rail header`() {
        val header = feed("tv/blocks/showcase-342-banner.json").toBanner()!!

        assertThat(header.title).isEqualTo("Tes héros se préparent pour Noël")
        assertThat(header.summary).isEqualTo("Des aventures pour fêter entre amis !")
        assertThat(header.actionLabel).isEqualTo("Découvrir la collection")
        assertThat(
            header.artwork.renditions[AspectRatio.Banner]!!
                .first()
                .width,
        ).isEqualTo(400)
        assertThat(feed("tv/blocks/home-379.json").toBanner()).isNull()

        val section = feed("tv/showcase-banner.json").toBanner()!!
        assertThat(section.title).isEqualTo("Jeunesse")
        assertThat(section.summary).isEqualTo("Suis les aventures exaltantes de tes héros favoris!")
        assertThat(section.artwork.logo).isNotNull()
        assertThat(section.actionLabel).isNull()
    }

    @Test
    fun `grid page exposes the next page link`() {
        val page = feed("tv/product-set-grid.json").toTilePage()

        assertThat(page.title).isEqualTo("Succès québécois")
        assertThat(
            page.tiles.map {
                it.title
            },
        ).containsExactly("Piano public", "Expo 67: Mission impossible", "Ces gars-là", "Like-moi!")
        assertThat(page.nextUrl).endsWith("blocks/20?limit=20&page=2&slug=succes-quebecois")
        assertThat(page.copy(nextUrl = null).nextUrl).isNull()
    }

    @Test
    fun `showcase tabs are trimmed and the featured tab is flagged`() {
        val tabs = feed("tv/showcase-product-sets.json").toShowcaseTabs()

        assertThat(
            tabs.map { it.title },
        ).containsExactly("En vedette", "2 à 5 ans", "6 à 8 ans", "9 à 12 ans").inOrder()
        assertThat(tabs.map { it.isFeatured }).containsExactly(true, false, false, false).inOrder()
        assertThat(tabs.first().slug).isEqualTo("jeunesse")
    }

    @Test
    fun `seasons are listed in ascending order`() {
        val seasons = feed("tv/product-seasons.json").toSeasons()

        assertThat(seasons.map { it.number }).containsExactly(1, 2).inOrder()
        assertThat(seasons.first().title).isEqualTo("Saison 1")
        assertThat(feed("tv-movie/product-seasons.json").toSeasons()).isEmpty()
    }

    @Test
    fun `product information splits labelled credits and prefers structured banner fields`() {
        val info =
            parser
                .information(fixture("tv/product-informations.json"))
                .entry
                .single()
                .extensions

        assertThat(info.productKind()).isEqualTo(ProductKind.Series)
        val mapped = info.toProductInfo(bannerGenres = listOf("Compétition"), bannerRating = "G", bannerYear = 2024)
        assertThat(mapped.credits)
            .containsAtLeast(
                Credit("Animation", "Eve Côté"),
                Credit("Réalisation", "Brian Desgagné"),
                Credit("Maison de production", "Zone3-V inc."),
                Credit("Pays d'origine", "Canada, Québec"),
                Credit("Cible", "Grand public"),
            ).inOrder()
        assertThat(mapped.credits.map { it.label }).doesNotContain("") // empty actors/screenwriters/themes dropped
        assertThat(mapped.genres).containsExactly("Compétition")
        assertThat(mapped.rating).isEqualTo("G")
        assertThat(mapped.productionYear).isEqualTo(2024)
        assertThat(mapped.hasDescribedVideo).isTrue()

        val fromStrings = info.toProductInfo(bannerGenres = emptyList(), bannerRating = null, bannerYear = null)
        assertThat(fromStrings.genres).containsExactly("Compétition")
        assertThat(fromStrings.rating).isEqualTo("G")
        assertThat(fromStrings.productionYear).isEqualTo(2025)
    }

    @Test
    fun `film information says MOVIE`() {
        val info =
            parser
                .information(fixture("tv-movie/product-informations.json"))
                .entry
                .single()
                .extensions

        assertThat(info.productKind()).isEqualTo(ProductKind.Movie)
        assertThat(info.copy(productType = "PODCAST").productKind()).isNull()
        assertThat(info.toProductInfo(emptyList(), null, null).productionYear).isEqualTo(1991)
    }

    @Test
    fun `live schedule has the stream, now and next`() {
        val schedule = feed("tv/schedule-telequebec.json").toLiveSchedule(LiveChannel.TeleQuebec)!!

        assertThat(schedule.video).isEqualTo(VideoRef("6406690553112"))
        assertThat(schedule.now.title).isEqualTo("10 jours encore sans maman")
        assertThat(schedule.now.startsAt).isEqualTo(Instant.parse("2026-12-08T17:00:08Z"))
        assertThat(schedule.next!!.title).isEqualTo("Jette pas ça!")
        assertThat(schedule.next!!.episodeTitle).isEqualTo("S1 Épisode 4 - Grille de BBQ rouillée")
        assertThat(schedule.next!!.productSlug).isEqualTo("jette-pas-ca")
        assertThat(schedule.next!!.startsAt).isEqualTo(Instant.parse("2026-12-08T18:44:36Z"))

        val jeunesse = feed("tv/schedule-jeunesse.json").toLiveSchedule(LiveChannel.Jeunesse)!!
        assertThat(jeunesse.video.videoId).isEqualTo("6391090845112")
    }

    @Test
    fun `schedule without a stream id or with a bad date degrades`() {
        val dto = feed("tv/schedule-telequebec.json")
        val noStream = dto.copy(entry = dto.entry.map { it.copy(extensions = it.extensions.copy(brightcove = null)) })
        assertThat(noStream.toLiveSchedule(LiveChannel.TeleQuebec)).isNull()

        val badDates =
            dto.copy(
                entry =
                    dto.entry.map {
                        it.copy(
                            extensions = it.extensions.copy(startsAt = "demain", upNextContentTitle = null),
                        )
                    },
            )
        val schedule = badDates.toLiveSchedule(LiveChannel.TeleQuebec)!!
        assertThat(schedule.now.startsAt).isNull()
        assertThat(schedule.next).isNull()
    }

    @Test
    fun `clock times parse as minutes-seconds or hours-minutes-seconds`() {
        assertThat(parseClockTime("44:50")).isEqualTo(44.minutes + 50.seconds)
        assertThat(parseClockTime(" 1:02:03 ")).isEqualTo(1.hours + 2.minutes + 3.seconds)
        assertThat(parseClockTime("90")).isNull()
        assertThat(parseClockTime("a:b")).isNull()
        assertThat(parseClockTime("-1:00")).isNull()
        assertThat(parseClockTime("1:2:3:4")).isNull()
    }
}
