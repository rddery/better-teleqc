package ca.betterteleqc.tv.feature.browse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import ca.betterteleqc.tv.core.data.catalog.CatalogRepository
import ca.betterteleqc.tv.core.data.ui.RefreshableLoad
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.DataException
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.Tile
import ca.betterteleqc.tv.core.model.TilePage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A collection grid: [tiles] accumulate across pages; [hasMore] is false once the last page is in. */
data class ProductSetUi(
    val title: String,
    val tiles: List<Tile>,
    val isLoadingMore: Boolean = false,
    val loadMoreError: DataError? = null,
    val hasMore: Boolean = false,
)

@HiltViewModel
class ProductSetViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val catalog: CatalogRepository,
    ) : ViewModel() {
        private val slug = savedStateHandle.toRoute<ProductSetRoute>().slug
        private val first = RefreshableLoad(viewModelScope) { force -> catalog.productSet(slug, force) }
        private val more = MutableStateFlow(MorePages())

        /** Every `nextUrl` already requested (and not failed): the same page is never fetched twice. */
        private val requested = mutableSetOf<String>()

        val state: StateFlow<LoadState<ProductSetUi>> =
            combine(first.state, more) { loaded, more -> loaded.toUi(more) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LoadState.Loading)

        fun retry() = first.refresh()

        /** Called when focus reaches the last rows: fetches the next page unless one is in flight or failed. */
        fun loadMore() {
            val page = (first.state.value as? LoadState.Ready)?.value ?: return
            val current = more.value.forPage(page)
            if (current.isLoading || current.error != null) return
            fetch(page, current)
        }

        /** The footer's retry button after a failed page. */
        fun retryLoadMore() {
            val page = (first.state.value as? LoadState.Ready)?.value ?: return
            val current = more.value.forPage(page)
            if (current.isLoading) return
            fetch(page, current.copy(error = null))
        }

        private fun fetch(
            page: TilePage,
            current: MorePages,
        ) {
            if (more.value.base != page) requested.clear()
            val url = current.nextUrl ?: page.nextUrl.takeIf { !current.started } ?: return
            if (!requested.add(url)) return
            more.value = current.copy(isLoading = true, error = null)
            viewModelScope.launch {
                try {
                    val next = catalog.productSetPage(url)
                    more.update {
                        it.forPage(page).copy(
                            tiles = it.forPage(page).tiles + next.tiles,
                            nextUrl = next.nextUrl,
                            started = true,
                            isLoading = false,
                        )
                    }
                } catch (e: DataException) {
                    requested -= url
                    more.update { it.forPage(page).copy(isLoading = false, error = e.error) }
                }
            }
        }

        /** Pages after the first. Valid only for [base]: a refreshed first page starts the accumulation over. */
        private data class MorePages(
            val base: TilePage? = null,
            val tiles: List<Tile> = emptyList(),
            /** The link to the page after the last one loaded; only meaningful once [started]. */
            val nextUrl: String? = null,
            val started: Boolean = false,
            val isLoading: Boolean = false,
            val error: DataError? = null,
        ) {
            fun forPage(page: TilePage): MorePages = if (base == page) this else MorePages(base = page)
        }

        private fun LoadState<TilePage>.toUi(more: MorePages): LoadState<ProductSetUi> =
            when (this) {
                LoadState.Loading -> LoadState.Loading
                is LoadState.Failed -> this
                is LoadState.Ready -> {
                    val current = more.forPage(value)
                    val next = if (current.started) current.nextUrl else value.nextUrl
                    LoadState.Ready(
                        value =
                            ProductSetUi(
                                title = value.title,
                                tiles = value.tiles + current.tiles,
                                isLoadingMore = current.isLoading,
                                loadMoreError = current.error,
                                hasMore = next != null,
                            ),
                        isRefreshing = isRefreshing,
                        refreshError = refreshError,
                    )
                }
            }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
