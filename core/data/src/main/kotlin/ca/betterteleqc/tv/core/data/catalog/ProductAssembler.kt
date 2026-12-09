package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.Product
import ca.betterteleqc.tv.core.model.ProductInfo
import ca.betterteleqc.tv.core.model.ProductKind
import ca.betterteleqc.tv.core.model.Rail
import ca.betterteleqc.tv.core.model.RailStyle
import ca.betterteleqc.tv.core.model.Season
import ca.betterteleqc.tv.core.model.Tile
import ca.betterteleqc.tv.core.model.TileKind
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterException
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterParser
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterUrls
import ca.betterteleqc.tv.core.network.applicaster.EntryDto
import ca.betterteleqc.tv.core.network.applicaster.InformationEntryDto
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject

/**
 * A show or film page from four feeds read in parallel: the banner (required) and the information, seasons and
 * recommendations (optional: a failure leaves that part out and is reported).
 */
internal class ProductAssembler
    @Inject
    constructor(
        private val store: FeedStore,
        private val pages: PageAssembler,
        private val parser: ApplicasterParser,
        private val urls: ApplicasterUrls,
    ) {
        suspend fun load(
            slug: String,
            policy: ReadPolicy,
        ): Loaded<Product> =
            coroutineScope {
                val info =
                    async {
                        pages.optional(
                            urls.productInformation(slug),
                            policy,
                            FeedKind.Product,
                        ) { parser.information(it) }
                    }
                val seasons =
                    async {
                        pages.optional(
                            urls.productSeasons(slug),
                            policy,
                            FeedKind.Product,
                        ) { parser.feed(it).toSeasons() }
                    }
                val recommendations =
                    async {
                        pages.optional(urls.productRecommendations(slug), policy, FeedKind.Product) {
                            parser.feed(it).toRail(fallbackId = "recommendations", style = RailStyle.LandscapeMedium)
                        }
                    }
                val banner = store.read(urls.productBanner(slug), FeedKind.Product, policy) { parser.feed(it) }
                val bannerEntry =
                    banner.value.entry.firstOrNull { it.toTile() != null }
                        ?: throw ApplicasterException(DataError.NotFound)
                val parts = listOf(info.await(), seasons.await(), recommendations.await())
                Loaded(
                    value =
                        product(
                            slug = slug,
                            banner = bannerEntry,
                            info =
                                info
                                    .await()
                                    .value
                                    ?.entry
                                    ?.firstOrNull(),
                            seasons = seasons.await().value,
                            recommendations = recommendations.await().value,
                        ),
                    isStale = banner.isStale || parts.any { it.isStale },
                    error = banner.refreshError ?: parts.firstNotNullOfOrNull { it.error },
                )
            }

        private fun product(
            slug: String,
            banner: EntryDto,
            info: InformationEntryDto?,
            seasons: List<Season>?,
            recommendations: Rail?,
        ): Product {
            val hero = checkNotNull(banner.toTile())
            val kind = info?.extensions?.productKind() ?: guessKind(seasons, hero)
            val ext = banner.extensions
            return Product(
                slug = slug,
                kind = kind,
                title = banner.title.clean() ?: hero.title,
                summary = banner.summary.clean() ?: info?.summary.clean(),
                hero = hero,
                info =
                    info?.extensions?.toProductInfo(hero.genres, ext.rating, ext.productionYear)
                        ?: ProductInfo(
                            emptyList(),
                            hero.genres,
                            ext.rating.clean(),
                            ext.productionYear,
                            hasDescribedVideo = false,
                        ),
                seasons = if (kind == ProductKind.Movie) emptyList() else seasons.orEmpty(),
                recommendations = recommendations,
            )
        }

        /**
         * Without `product_type`: a season list that loaded empty means a film; if it did not load either, a banner
         * video with a duration is a film (a series banner has none).
         */
        private fun guessKind(
            seasons: List<Season>?,
            hero: Tile,
        ): ProductKind =
            when {
                seasons != null -> if (seasons.isEmpty()) ProductKind.Movie else ProductKind.Series
                hero.kind == TileKind.Series -> ProductKind.Series
                hero.duration != null -> ProductKind.Movie
                else -> ProductKind.Series
            }
    }
