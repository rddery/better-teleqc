package ca.betterteleqc.tv.feature.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import ca.betterteleqc.tv.core.data.catalog.CatalogRepository
import ca.betterteleqc.tv.core.data.personal.FavoritesRepository
import ca.betterteleqc.tv.core.data.personal.ProgressRepository
import ca.betterteleqc.tv.core.data.ui.RefreshableLoad
import ca.betterteleqc.tv.core.model.AspectRatio
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.Favorite
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.PlaybackProgress
import ca.betterteleqc.tv.core.model.Product
import ca.betterteleqc.tv.core.model.ProductKind
import ca.betterteleqc.tv.core.model.Tile
import ca.betterteleqc.tv.core.model.TileKind
import ca.betterteleqc.tv.core.model.url
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

/**
 * Show or film page: the product, its episodes for the selected season (series only), the resume point from
 * local progress, and the favourite flag.
 */
@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class DetailsViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val catalog: CatalogRepository,
        progress: ProgressRepository,
        private val favorites: FavoritesRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val slug = savedStateHandle.toRoute<DetailsRoute>().slug

        private val product = RefreshableLoad(viewModelScope) { force -> catalog.product(slug, force) }
        private val seasonRequest = MutableStateFlow(SeasonRequest())

        /** The episode list of the selected season; keeps what is on screen while the same season revalidates. */
        private val episodes: StateFlow<SeasonEpisodes?> =
            combine(product.state, seasonRequest) { productState, request ->
                (productState as? LoadState.Ready)
                    ?.value
                    ?.let { seasonOf(it, request.chosen) }
                    ?.let { EpisodeQuery(it, request.force, request.attempt) }
            }.distinctUntilChanged()
                .flatMapLatest { query -> if (query == null) flowOf(null) else episodesOf(query) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

        val state: StateFlow<LoadState<DetailsContent>> =
            combine(
                product.state,
                seasonRequest,
                episodes,
                progress.forProduct(slug),
                favorites.isFavorite(slug),
            ) { productState, request, seasonEpisodes, saved, isFavorite ->
                when (productState) {
                    LoadState.Loading -> LoadState.Loading
                    is LoadState.Failed -> productState
                    is LoadState.Ready ->
                        LoadState.Ready(
                            value = content(productState.value, request.chosen, seasonEpisodes, saved, isFavorite),
                            isRefreshing = productState.isRefreshing,
                            refreshError = productState.refreshError,
                        )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LoadState.Loading)

        fun retry() = product.refresh()

        fun retryEpisodes() = seasonRequest.update { it.copy(force = true, attempt = it.attempt + 1) }

        /** Shows the episodes of [number] (called when the season button is clicked, not on focus). */
        fun selectSeason(number: Int) =
            seasonRequest.update { SeasonRequest(chosen = number, attempt = it.attempt + 1) }

        fun toggleFavorite() {
            val shown = (product.state.value as? LoadState.Ready)?.value ?: return
            viewModelScope.launch { favorites.toggle(shown.toFavorite()) }
        }

        private fun episodesOf(query: EpisodeQuery): Flow<SeasonEpisodes> =
            flow {
                catalog.episodes(slug, query.season, query.force).collect { next ->
                    val current = episodes.value
                    val keep =
                        next is LoadState.Loading &&
                            !query.force &&
                            current?.season == query.season &&
                            current.state is LoadState.Ready
                    emit(if (keep) current else SeasonEpisodes(query.season, next))
                }
            }

        private fun content(
            shown: Product,
            chosenSeason: Int?,
            seasonEpisodes: SeasonEpisodes?,
            saved: List<PlaybackProgress>,
            isFavorite: Boolean,
        ): DetailsContent {
            val season = seasonOf(shown, chosenSeason)
            val fractions = saved.associate { it.video.videoId to it.fraction }
            val list =
                when {
                    season == null -> null
                    seasonEpisodes?.season == season -> seasonEpisodes.state.withProgress(fractions)
                    else -> LoadState.Loading
                }
            return DetailsContent(shown, primaryAction(shown, saved), isFavorite, season, list)
        }

        private fun Product.toFavorite(): Favorite =
            Favorite(
                productSlug = slug,
                title = title,
                kind = if (kind == ProductKind.Series) TileKind.Series else TileKind.Movie,
                addedAt = clock.instant(),
                landscapeImageUrl = hero.artwork.url(AspectRatio.Landscape, LANDSCAPE_WIDTH_PX),
                posterImageUrl = hero.artwork.url(AspectRatio.Poster, POSTER_WIDTH_PX),
            )

        private data class SeasonRequest(
            val chosen: Int? = null,
            val force: Boolean = false,
            val attempt: Int = 0,
        )

        private data class EpisodeQuery(
            val season: Int,
            val force: Boolean,
            val attempt: Int,
        )

        private data class SeasonEpisodes(
            val season: Int,
            val state: LoadState<List<Tile>>,
        )

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L

            /** Sizes the local favourites rails draw, so the stored image is the one they ask for. */
            const val LANDSCAPE_WIDTH_PX = 496
            const val POSTER_WIDTH_PX = 315
        }
    }

/** The season shown for a series: [chosen], else the hero's season, else the first one; null for films. */
private fun seasonOf(
    product: Product,
    chosen: Int?,
): Int? {
    if (product.kind != ProductKind.Series || product.seasons.isEmpty()) return null
    val numbers = product.seasons.map { it.number }
    return listOfNotNull(chosen, product.hero.seasonNumber).firstOrNull { it in numbers } ?: numbers.first()
}

/** Resume the most recently watched unfinished video, else play the hero. */
private fun primaryAction(
    product: Product,
    saved: List<PlaybackProgress>,
): PrimaryAction? {
    val unfinished = saved.firstOrNull { !it.isFinished }
    if (unfinished != null) {
        val point = ResumePoint(unfinished.seasonNumber, unfinished.episodeNumber)
        return PrimaryAction(unfinished.video, point, product.hero.playLabel)
    }
    val video = product.hero.video ?: (product.hero.destination as? Destination.Play)?.video
    return video?.let { PrimaryAction(it, resume = null, heroLabel = product.hero.playLabel) }
}

private fun LoadState<List<Tile>>.withProgress(fractions: Map<String, Float>): LoadState<List<Tile>> =
    when (this) {
        is LoadState.Ready ->
            copy(
                value =
                    value.map { tile ->
                        val fraction = tile.video?.let { fractions[it.videoId] }
                        if (fraction != null && fraction > 0f) tile.copy(progress = fraction) else tile
                    },
            )
        else -> this
    }
