package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.data.personal.FavoritesRepository
import ca.betterteleqc.tv.core.data.personal.ProgressRepository
import ca.betterteleqc.tv.core.model.BrowseContent
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.HomeContent
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.Product
import ca.betterteleqc.tv.core.model.ShowcaseContent
import ca.betterteleqc.tv.core.model.Tile
import ca.betterteleqc.tv.core.model.TilePage
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterException
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterParser
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterUrls
import ca.betterteleqc.tv.core.network.applicaster.EntryDto
import ca.betterteleqc.tv.core.network.applicaster.FeedDto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import javax.inject.Inject

internal class DefaultCatalogRepository
    @Inject
    constructor(
        private val store: FeedStore,
        private val pages: PageAssembler,
        private val products: ProductAssembler,
        private val parser: ApplicasterParser,
        private val urls: ApplicasterUrls,
        private val progress: ProgressRepository,
        private val favorites: FavoritesRepository,
        @param:CatalogDispatcher private val dispatcher: CoroutineDispatcher,
    ) : CatalogRepository {
        override fun home(forceRefresh: Boolean): Flow<LoadState<HomeContent>> {
            val remote = staleWhileRevalidate(forceRefresh) { policy -> loadHome(policy) }.flowOn(dispatcher)
            return combine(remote, progress.continueWatching(), favorites.favorites()) { state, watching, favs ->
                state.map { home -> home.copy(rails = home.rails.fillLocalRails(watching, favs)) }
            }
        }

        private suspend fun loadHome(policy: ReadPolicy): Loaded<HomeContent> =
            coroutineScope {
                val hero = async { pages.optional(urls.homeHero(), policy) { parser.feed(it).toTiles() } }
                val page = store.read(urls.home(), FeedKind.Page, policy) { parser.page(it).entry }
                val rails = pages.rails(page.value, policy)
                val heroResult = hero.await()
                Loaded(
                    value = HomeContent(hero = heroResult.value.orEmpty(), rails = rails.value),
                    isStale = page.isStale || rails.isStale || heroResult.isStale,
                    error = page.refreshError ?: rails.error ?: heroResult.error,
                )
            }

        override fun browse(forceRefresh: Boolean): Flow<LoadState<BrowseContent>> =
            staleWhileRevalidate(forceRefresh) { policy ->
                val page = store.read(urls.browse(), FeedKind.Page, policy) { parser.page(it).entry }
                val rails = pages.rails(page.value, policy)
                Loaded(BrowseContent(rails.value), page.isStale || rails.isStale, page.refreshError ?: rails.error)
            }.flowOn(dispatcher)

        override fun showcase(
            slug: String,
            forceRefresh: Boolean,
        ): Flow<LoadState<ShowcaseContent>> =
            staleWhileRevalidate(forceRefresh) { policy ->
                coroutineScope {
                    val banner =
                        async { pages.optional(urls.showcaseBanner(slug), policy) { parser.feed(it).toBanner() } }
                    val tabs =
                        async { pages.optional(urls.showcaseTabs(slug), policy) { parser.feed(it).toShowcaseTabs() } }
                    val page = store.read(urls.showcase(slug), FeedKind.Page, policy) { parser.page(it).entry }
                    val rails = pages.rails(page.value, policy)
                    val parts = listOf(banner.await(), tabs.await())
                    Loaded(
                        value = ShowcaseContent(slug, banner.await().value, tabs.await().value.orEmpty(), rails.value),
                        isStale = page.isStale || rails.isStale || parts.any { it.isStale },
                        error = page.refreshError ?: rails.error ?: parts.firstNotNullOfOrNull { it.error },
                    )
                }
            }.flowOn(dispatcher)

        override fun product(
            slug: String,
            forceRefresh: Boolean,
        ): Flow<LoadState<Product>> =
            staleWhileRevalidate(forceRefresh) { policy -> products.load(slug, policy) }.flowOn(dispatcher)

        override fun episodes(
            slug: String,
            season: Int,
            forceRefresh: Boolean,
        ): Flow<LoadState<List<Tile>>> =
            staleWhileRevalidate(forceRefresh) { policy ->
                store
                    .read(
                        urls.seasonEpisodes(slug, season),
                        FeedKind.Product,
                        policy,
                    ) { parser.feed(it).toTiles() }
                    .toLoaded()
            }.flowOn(dispatcher)

        override fun productSet(
            slug: String,
            forceRefresh: Boolean,
        ): Flow<LoadState<TilePage>> =
            staleWhileRevalidate(forceRefresh) { policy ->
                store.read(urls.productSet(slug), FeedKind.Product, policy) { parser.feed(it).toTilePage() }.toLoaded()
            }.flowOn(dispatcher)

        override suspend fun productSetPage(nextUrl: String): TilePage =
            readOnce(urls.feed(nextUrl), FeedKind.Product) {
                it.toTilePage()
            }

        override suspend fun search(query: String): List<Tile> {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return emptyList()
            return readOnce(urls.search(trimmed), FeedKind.Search) { it.toTiles() }
        }

        override suspend fun playNext(feedUrl: String): Tile? =
            readOnce(urls.feed(feedUrl), FeedKind.Linked) {
                it.toTiles().firstOrNull()
            }

        override suspend fun trailer(feedUrl: String): Tile? =
            readOnce(urls.feed(feedUrl), FeedKind.Linked) {
                it.toTiles().firstOrNull()
            }

        /** One-shot read for pagination, search and linked feeds: a fresh copy if any, else the network. */
        private suspend fun <T> readOnce(
            url: HttpUrl?,
            kind: FeedKind,
            map: (FeedDto<EntryDto>) -> T,
        ): T {
            // A URL outside the API (or garbage) from the CMS is treated as a missing feed.
            val checked = url ?: throw ApplicasterException(DataError.NotFound)
            return withContext(
                dispatcher,
            ) { store.read(checked, kind, ReadPolicy.Fresh) { map(parser.feed(it)) }.value }
        }
    }
