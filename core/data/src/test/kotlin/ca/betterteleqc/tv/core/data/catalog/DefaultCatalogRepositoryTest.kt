package ca.betterteleqc.tv.core.data.catalog

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.Favorite
import ca.betterteleqc.tv.core.model.HomeContent
import ca.betterteleqc.tv.core.model.LiveChannel
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.PlaybackProgress
import ca.betterteleqc.tv.core.model.ProductKind
import ca.betterteleqc.tv.core.model.RailStyle
import ca.betterteleqc.tv.core.model.TileKind
import ca.betterteleqc.tv.core.model.VideoRef
import ca.betterteleqc.tv.core.network.TeleQcJson
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterException
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterParser
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterUrls
import ca.betterteleqc.tv.core.testing.FakeFavoritesRepository
import ca.betterteleqc.tv.core.testing.FakeProgressRepository
import ca.betterteleqc.tv.core.testing.FixtureBackend
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.time.Duration.Companion.minutes

/** The whole chain on the captured responses: URLs → FixtureBackend → FeedStore → parser → mappers → model. */
class DefaultCatalogRepositoryTest {
    private val scope = TestScope(StandardTestDispatcher())
    private val backend = FixtureBackend()
    private val clock = MutableClock()
    private val cache = InMemoryFeedCache()
    private val progress = FakeProgressRepository()
    private val favorites = FakeFavoritesRepository()
    private val urls = ApplicasterUrls()
    private val parser = ApplicasterParser(TeleQcJson)

    private fun repository(store: FeedStore = FeedStore(backend, cache, clock)) =
        DefaultCatalogRepository(
            store = store,
            pages = PageAssembler(store, parser, urls),
            products = ProductAssembler(store, PageAssembler(store, parser, urls), parser, urls),
            parser = parser,
            urls = urls,
            progress = progress,
            favorites = favorites,
            dispatcher = StandardTestDispatcher(scope.testScheduler),
        )

    private val repo = repository()

    private fun liveRepository() =
        DefaultLiveRepository(
            FeedStore(backend, cache, clock),
            parser,
            urls,
            StandardTestDispatcher(scope.testScheduler),
        )

    private suspend fun <T> Flow<LoadState<T>>.ready(): LoadState.Ready<T> =
        filterIsInstance<LoadState.Ready<T>>().first { !it.isRefreshing }

    @Test
    fun `home keeps the CMS order, hides empty and login-only blocks, and has the hero`() =
        scope.runTest {
            val home = repo.home().ready().value

            assertThat(home.hero.map { it.title }).hasSize(4)
            // Captured blocks only (others answer 404 here); local rails are dropped while empty.
            assertThat(home.rails.map { it.title })
                .containsExactly(
                    "Ciné-cadeau",
                    "Calendrier de l'avent: 24 jours de magie!",
                    "Films incontournables",
                    "Les classiques de Ciné-cadeau",
                    "Parcourir",
                ).inOrder()
            assertThat(home.rails.map { it.style })
                .containsExactly(
                    RailStyle.Posters,
                    RailStyle.Editorial,
                    RailStyle.LandscapeLarge,
                    RailStyle.LandscapeMedium,
                    RailStyle.Sections,
                ).inOrder()
            assertThat(home.rails.first().seeAll).isEqualTo(Destination.ProductSet("cine-cadeau"))
            // Login-only and promotional blocks are never requested.
            assertThat(backend.requested("user-viewed-products")).isEqualTo(0)
            assertThat(backend.requested("favorites/list")).isEqualTo(0)
            assertThat(backend.requested("blocks/379")).isEqualTo(0)
        }

    @Test
    fun `home starts with the on-device rails, whatever the CMS layout, and updates them live`() =
        scope.runTest {
            repo.home().test {
                var home = awaitReady()
                assertThat(home.rails.map { it.style }).doesNotContain(RailStyle.ContinueWatching)

                progress.save(
                    PlaybackProgress(
                        video = VideoRef("ref:100771740"),
                        title = "Épisode 1",
                        position = 10.minutes,
                        duration = 45.minutes,
                        updatedAt = clock.now,
                        productSlug = "epique",
                        imageUrl = "https://img/e1.jpg",
                    ),
                )
                home = awaitReady()
                assertThat(home.rails[0].style).isEqualTo(RailStyle.ContinueWatching)
                assertThat(home.rails[0].title).isEqualTo("Continuer à regarder")
                assertThat(home.rails[1].title).isEqualTo("Ciné-cadeau")
                val tile = home.rails[0].tiles.single()
                assertThat((tile.destination as Destination.Play).video).isEqualTo(VideoRef("ref:100771740"))
                assertThat(tile.progress).isWithin(0.01f).of(10f / 45f)
                assertThat(
                    tile.artwork.renditions.values
                        .single()
                        .single()
                        .url,
                ).isEqualTo("https://img/e1.jpg")

                favorites.add(
                    Favorite("epique", "Épique", TileKind.Series, clock.now, posterImageUrl = "https://img/p.jpg"),
                )
                home = awaitReady()
                val favs = home.rails.single { it.style == RailStyle.Favorites }
                assertThat(favs.title).isEqualTo("Mes favoris")
                assertThat(favs.tiles.single().destination).isEqualTo(Destination.Product("epique"))
                // Right under Continue watching, above every CMS rail.
                assertThat(home.rails.indexOf(favs)).isEqualTo(1)
                assertThat(home.rails.drop(2).map { it.style })
                    .containsNoneOf(RailStyle.ContinueWatching, RailStyle.Favorites)
                cancelAndIgnoreRemainingEvents()
            }
        }

    /** Next settled home (skips Loading and refreshing emissions). */
    private suspend fun ReceiveTurbine<LoadState<HomeContent>>.awaitReady(): HomeContent {
        while (true) {
            val item = awaitItem()
            if (item is LoadState.Ready && !item.isRefreshing) return item.value
        }
    }

    @Test
    fun `a second visit is served from cache without network, then refreshed when stale`() =
        scope.runTest {
            repo.home().ready()
            val served = backend.served.size

            // Fresh: nothing that loaded is fetched again (uncaptured blocks 404 and are retried, never cached).
            repo.home().ready()
            assertThat(backend.served.size).isEqualTo(served)

            // Stale: the cached screen shows first (refreshing), then the network refresh.
            clock.advance(11.minutes)
            repository().home().test {
                assertThat(awaitItem()).isEqualTo(LoadState.Loading)
                assertThat((awaitItem() as LoadState.Ready).isRefreshing).isTrue()
                val refreshed = awaitItem() as LoadState.Ready
                assertThat(refreshed.isRefreshing).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(backend.served.size).isEqualTo(2 * served)
        }

    @Test
    fun `offline with a cache shows the cached home with the error, without a cache fails`() =
        scope.runTest {
            backend.offline = true
            assertThat(
                repo
                    .home()
                    .filterIsInstance<LoadState.Failed>()
                    .first()
                    .error,
            ).isEqualTo(DataError.Network)

            backend.offline = false
            repo.home().ready()
            backend.offline = true
            clock.advance(11.minutes)
            val state = repository().home(forceRefresh = true).ready()
            assertThat(state.refreshError).isEqualTo(DataError.Network)
            assertThat(state.value.rails).isNotEmpty()
        }

    @Test
    fun `a page whose every block fails is a failure, one failing block only drops that rail`() =
        scope.runTest {
            listOf("350", "390", "353", "363", "108").forEach {
                backend.failing[urls.feed("${ApplicasterUrls.DEFAULT_BASE_URL}tv/pages/747/blocks/$it?").toString()] =
                    DataError.Server(502)
            }
            // home() stays open for the local rails, so take the first settled state rather than the last.
            val failed = repo.home().first { it !is LoadState.Loading }
            assertThat(failed).isEqualTo(LoadState.Failed(DataError.Server(502)))

            backend.failing.clear()
            backend.failing[urls.feed("${ApplicasterUrls.DEFAULT_BASE_URL}tv/pages/747/blocks/390?").toString()] =
                DataError.Server(502)
            val partial = repository(FeedStore(backend, InMemoryFeedCache(), clock)).home().ready()
            assertThat(partial.value.rails).hasSize(4)
            assertThat(partial.refreshError).isEqualTo(DataError.Server(502))
        }

    @Test
    fun `browse lists sections`() =
        scope.runTest {
            val browse = repo.browse().ready().value

            assertThat(browse.rails.single().title).isEqualTo("Catégories")
            assertThat(
                browse.rails
                    .single()
                    .tiles
                    .map { it.destination },
            ).contains(Destination.Showcase("films"))
        }

    @Test
    fun `showcase has its banner, tabs and rails with the featured banner on top of its grid`() =
        scope.runTest {
            val showcase = repo.showcase("jeunesse").ready().value

            assertThat(showcase.banner!!.title).isEqualTo("Jeunesse")
            assertThat(
                showcase.tabs.map {
                    it.slug
                },
            ).containsExactly("jeunesse", "jeunesse-2-5-ans", "jeunesse-6-8-ans", "jeunesse-9-12-ans").inOrder()
            val featured = showcase.rails.single { it.style == RailStyle.Featured }
            assertThat(featured.header!!.title).isEqualTo("Tes héros se préparent pour Noël")
            assertThat(featured.seeAll).isEqualTo(Destination.ProductSet("emissions-de-noel"))
            assertThat(showcase.rails.map { it.title })
                .containsExactly(
                    "Les plus populaires",
                    "Nouveautés",
                    "Tes héros se préparent pour Noël",
                    "Films de Noël pour les petits",
                    "Tes héros préférés",
                ).inOrder()
        }

    @Test
    fun `series page has credits, seasons in order and recommendations, episodes load per season`() =
        scope.runTest {
            val product = repo.product("epique").ready().value

            assertThat(product.kind).isEqualTo(ProductKind.Series)
            assertThat(product.title).isEqualTo("Épique")
            assertThat(product.summary).startsWith("Animée par Eve Côté")
            assertThat(product.hero.video).isEqualTo(VideoRef("ref:100829590", "ff956be5-e11d-40d7-adf1-08df7cb81b12"))
            assertThat(product.info.rating).isEqualTo("G")
            assertThat(product.info.hasDescribedVideo).isTrue()
            assertThat(product.seasons.map { it.number }).containsExactly(1, 2).inOrder()
            assertThat(
                product.recommendations!!
                    .tiles
                    .single()
                    .title,
            ).isEqualTo("La langue dans ma poche")

            val episodes = repo.episodes("epique", 1).ready().value
            assertThat(episodes.map { it.episodeNumber }).containsExactly(1, 2, 3, 4).inOrder()
        }

    @Test
    fun `film page is a movie with no seasons and never asks for episodes`() =
        scope.runTest {
            val film = repo.product("le-prince-des-marees").ready().value

            assertThat(film.kind).isEqualTo(ProductKind.Movie)
            assertThat(film.seasons).isEmpty()
            assertThat(film.hero.duration).isNotNull()
            assertThat(film.info.productionYear).isEqualTo(1991)
            assertThat(backend.requested("seasons/1/episodes")).isEqualTo(0)
        }

    @Test
    fun `episodes of a film surface the server error`() =
        scope.runTest {
            assertThat(
                repo.episodes("le-prince-des-marees", 1).last(),
            ).isEqualTo(LoadState.Failed(DataError.Server(500)))
        }

    @Test
    fun `product kind is guessed when information is missing`() =
        scope.runTest {
            backend.failing[urls.productInformation("le-prince-des-marees").toString()] = DataError.Network
            assertThat(
                repo
                    .product("le-prince-des-marees")
                    .ready()
                    .value.kind,
            ).isEqualTo(ProductKind.Movie)

            backend.failing[urls.productInformation("epique").toString()] = DataError.Network
            assertThat(
                repo
                    .product("epique")
                    .ready()
                    .value.kind,
            ).isEqualTo(ProductKind.Series)

            // Neither information nor seasons: a banner video with a duration is a film.
            backend.failing[urls.productSeasons("le-prince-des-marees").toString()] = DataError.Network
            val film =
                repository(
                    FeedStore(backend, InMemoryFeedCache(), clock),
                ).product("le-prince-des-marees").ready()
            assertThat(film.value.kind).isEqualTo(ProductKind.Movie)
            assertThat(film.value.info.credits).isEmpty()
            assertThat(film.refreshError).isEqualTo(DataError.Network)
        }

    @Test
    fun `unknown product is not found`() =
        scope.runTest {
            assertThat(repo.product("nope").last()).isEqualTo(LoadState.Failed(DataError.NotFound))
        }

    @Test
    fun `collection grid pages follow the next link`() =
        scope.runTest {
            val first = repo.productSet("succes-quebecois").ready().value
            assertThat(first.tiles).hasSize(4)
            assertThat(first.nextUrl).isNotNull()

            val e = runCatching { repo.productSetPage(first.nextUrl!!) }.exceptionOrNull() as ApplicasterException
            assertThat(e.error).isEqualTo(DataError.NotFound) // page 2 was not captured
            assertThat(backend.requested("page=2")).isEqualTo(1)

            val foreign =
                runCatching {
                    repo.productSetPage(
                        "https://evil.example/next",
                    )
                }.exceptionOrNull() as ApplicasterException
            assertThat(foreign.error).isEqualTo(DataError.NotFound)
            assertThat(backend.requested("evil")).isEqualTo(0)
        }

    @Test
    fun `search trims the query and skips blank ones`() =
        scope.runTest {
            assertThat(repo.search("   ")).isEmpty()
            assertThat(backend.requests).isEmpty()
            assertThat(repo.search(" passe ").map { it.title }).contains("Passe-Partout")
        }

    @Test
    fun `play next and trailer feeds resolve to a playable tile`() =
        scope.runTest {
            val next = repo.playNext("${ApplicasterUrls.DEFAULT_BASE_URL}tv/vod-play-next/31804")!!
            assertThat(
                (next.destination as Destination.Play).video,
            ).isEqualTo(VideoRef("ref:100836721", "ff956be5-e11d-40d7-adf1-08df7cb81b12"))
            assertThat(next.playNext!!.feedUrl).endsWith("/vod-play-next/6412")

            val trailer = repo.trailer("${ApplicasterUrls.DEFAULT_BASE_URL}tv/trailers/32889")!!
            assertThat(trailer.video!!.videoId).isEqualTo("ref:100933370")
        }

    @Test
    fun `live schedule for both channels`() =
        scope.runTest {
            val tq = liveRepository().schedule(LiveChannel.TeleQuebec).ready().value
            assertThat(tq.video.videoId).isEqualTo("6406690553112")
            assertThat(tq.next!!.title).isEqualTo("Jette pas ça!")
            assertThat(
                liveRepository()
                    .schedule(LiveChannel.Jeunesse)
                    .ready()
                    .value.video.videoId,
            ).isEqualTo("6391090845112")
        }
}
