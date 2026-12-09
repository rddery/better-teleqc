package ca.betterteleqc.tv.core.testing

import ca.betterteleqc.tv.core.data.catalog.CatalogRepository
import ca.betterteleqc.tv.core.data.catalog.LiveRepository
import ca.betterteleqc.tv.core.model.BrowseContent
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.DataException
import ca.betterteleqc.tv.core.model.HomeContent
import ca.betterteleqc.tv.core.model.LiveChannel
import ca.betterteleqc.tv.core.model.LiveSchedule
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.Product
import ca.betterteleqc.tv.core.model.ShowcaseContent
import ca.betterteleqc.tv.core.model.Tile
import ca.betterteleqc.tv.core.model.TilePage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Scriptable [CatalogRepository]. Every flow starts [LoadState.Loading]; set the state a test needs with the
 * `*State` functions (the same flow instance is returned for the same arguments, so a screen sees later
 * updates). `forceRefresh` calls are recorded in [refreshes] (`"home"`, `"product/epique"`…).
 * Suspend functions answer from the maps, or throw [DataException] with [error] when it is set.
 */
class FakeCatalogRepository : CatalogRepository {
    val homeState = MutableStateFlow<LoadState<HomeContent>>(LoadState.Loading)
    val browseState = MutableStateFlow<LoadState<BrowseContent>>(LoadState.Loading)
    private val showcases = HashMap<String, MutableStateFlow<LoadState<ShowcaseContent>>>()
    private val products = HashMap<String, MutableStateFlow<LoadState<Product>>>()
    private val episodes = HashMap<Pair<String, Int>, MutableStateFlow<LoadState<List<Tile>>>>()
    private val productSets = HashMap<String, MutableStateFlow<LoadState<TilePage>>>()

    /** Next grid pages by `nextUrl`. */
    val pages = HashMap<String, TilePage>()

    /** Search answer for a query; unknown queries return an empty list. */
    val searchResults = HashMap<String, List<Tile>>()
    val searchQueries = mutableListOf<String>()
    val playNextTiles = HashMap<String, Tile>()
    val trailers = HashMap<String, Tile>()

    /** When set, every suspend function throws `DataException(error)`. */
    var error: DataError? = null

    val refreshes = mutableListOf<String>()

    fun showcaseState(slug: String) = showcases.getOrPut(slug) { MutableStateFlow(LoadState.Loading) }

    fun productState(slug: String) = products.getOrPut(slug) { MutableStateFlow(LoadState.Loading) }

    fun episodesState(
        slug: String,
        season: Int,
    ) = episodes.getOrPut(slug to season) { MutableStateFlow(LoadState.Loading) }

    fun productSetState(slug: String) = productSets.getOrPut(slug) { MutableStateFlow(LoadState.Loading) }

    override fun home(forceRefresh: Boolean): Flow<LoadState<HomeContent>> = record(forceRefresh, "home", homeState)

    override fun browse(forceRefresh: Boolean): Flow<LoadState<BrowseContent>> =
        record(forceRefresh, "browse", browseState)

    override fun showcase(
        slug: String,
        forceRefresh: Boolean,
    ): Flow<LoadState<ShowcaseContent>> = record(forceRefresh, "showcase/$slug", showcaseState(slug))

    override fun product(
        slug: String,
        forceRefresh: Boolean,
    ): Flow<LoadState<Product>> = record(forceRefresh, "product/$slug", productState(slug))

    override fun episodes(
        slug: String,
        season: Int,
        forceRefresh: Boolean,
    ): Flow<LoadState<List<Tile>>> = record(forceRefresh, "episodes/$slug/$season", episodesState(slug, season))

    override fun productSet(
        slug: String,
        forceRefresh: Boolean,
    ): Flow<LoadState<TilePage>> = record(forceRefresh, "productSet/$slug", productSetState(slug))

    override suspend fun productSetPage(nextUrl: String): TilePage {
        failIfSet()
        return pages[nextUrl] ?: throw DataException(DataError.NotFound)
    }

    override suspend fun search(query: String): List<Tile> {
        searchQueries += query
        failIfSet()
        return searchResults[query].orEmpty()
    }

    override suspend fun playNext(feedUrl: String): Tile? {
        failIfSet()
        return playNextTiles[feedUrl]
    }

    override suspend fun trailer(feedUrl: String): Tile? {
        failIfSet()
        return trailers[feedUrl]
    }

    private fun <T> record(
        forceRefresh: Boolean,
        name: String,
        flow: Flow<T>,
    ): Flow<T> {
        if (forceRefresh) refreshes += name
        return flow
    }

    private fun failIfSet() {
        error?.let { throw DataException(it) }
    }
}

/** Scriptable [LiveRepository]: one state flow per channel, starting [LoadState.Loading]. */
class FakeLiveRepository : LiveRepository {
    private val states = HashMap<LiveChannel, MutableStateFlow<LoadState<LiveSchedule>>>()
    val refreshes = mutableListOf<LiveChannel>()

    fun scheduleState(channel: LiveChannel) = states.getOrPut(channel) { MutableStateFlow(LoadState.Loading) }

    override fun schedule(
        channel: LiveChannel,
        forceRefresh: Boolean,
    ): Flow<LoadState<LiveSchedule>> {
        if (forceRefresh) refreshes += channel
        return scheduleState(channel)
    }
}
