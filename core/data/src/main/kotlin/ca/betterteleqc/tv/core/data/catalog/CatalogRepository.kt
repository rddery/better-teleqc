package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.BrowseContent
import ca.betterteleqc.tv.core.model.HomeContent
import ca.betterteleqc.tv.core.model.LiveChannel
import ca.betterteleqc.tv.core.model.LiveSchedule
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.Product
import ca.betterteleqc.tv.core.model.ShowcaseContent
import ca.betterteleqc.tv.core.model.Tile
import ca.betterteleqc.tv.core.model.TilePage
import kotlinx.coroutines.flow.Flow

/**
 * The Télé-Québec catalogue. Flows follow stale-while-revalidate ([LoadState]); `forceRefresh` goes to the
 * network first (retry, pull to refresh). Suspend functions throw
 * [ca.betterteleqc.tv.core.network.applicaster.ApplicasterException].
 */
interface CatalogRepository {
    /** Hero carousel and rails; the local "Continuer à regarder" and "Mes favoris" rails update live. */
    fun home(forceRefresh: Boolean = false): Flow<LoadState<HomeContent>>

    fun browse(forceRefresh: Boolean = false): Flow<LoadState<BrowseContent>>

    fun showcase(
        slug: String,
        forceRefresh: Boolean = false,
    ): Flow<LoadState<ShowcaseContent>>

    fun product(
        slug: String,
        forceRefresh: Boolean = false,
    ): Flow<LoadState<Product>>

    /** Only for series ([ca.betterteleqc.tv.core.model.ProductKind.Series]): the route fails for films. */
    fun episodes(
        slug: String,
        season: Int,
        forceRefresh: Boolean = false,
    ): Flow<LoadState<List<Tile>>>

    /** First page of a collection grid; load the rest with [productSetPage] and [TilePage.nextUrl]. */
    fun productSet(
        slug: String,
        forceRefresh: Boolean = false,
    ): Flow<LoadState<TilePage>>

    suspend fun productSetPage(nextUrl: String): TilePage

    /** Shows and films matching [query]; empty for a blank query. */
    suspend fun search(query: String): List<Tile>

    /** The episode a `play_next_feed_url` points to, or null if the feed has none. */
    suspend fun playNext(feedUrl: String): Tile?

    /** The trailer a `trailer_feed_url` points to, or null. */
    suspend fun trailer(feedUrl: String): Tile?
}

interface LiveRepository {
    fun schedule(
        channel: LiveChannel,
        forceRefresh: Boolean = false,
    ): Flow<LoadState<LiveSchedule>>
}
