package ca.betterteleqc.tv.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ca.betterteleqc.tv.core.data.catalog.CatalogRepository
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.DataException
import ca.betterteleqc.tv.core.model.Tile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import javax.inject.Inject

/** What the right-hand side of the screen shows. */
sealed interface SearchState {
    /** Fewer than [SearchViewModel.MIN_QUERY_LENGTH] characters typed: no request is made. */
    data object Idle : SearchState

    data object Loading : SearchState

    data class Results(
        val tiles: List<Tile>,
    ) : SearchState

    data class Empty(
        val query: String,
    ) : SearchState

    data class Error(
        val error: DataError,
    ) : SearchState
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel
    @Inject
    constructor(
        private val catalog: CatalogRepository,
    ) : ViewModel() {
        private val _query = MutableStateFlow("")

        /** Exactly what the on-screen keyboard has typed. */
        val query: StateFlow<String> = _query.asStateFlow()

        private val retries = MutableStateFlow(0)

        val results: StateFlow<SearchState> =
            combine(
                _query.debounce(DEBOUNCE_MS).map { it.trim() }.distinctUntilChanged(),
                retries,
            ) { query, _ -> query }
                .transformLatest { query ->
                    if (query.length < MIN_QUERY_LENGTH) {
                        emit(SearchState.Idle)
                    } else {
                        emit(SearchState.Loading)
                        emit(search(query))
                    }
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SearchState.Idle)

        fun onQueryChange(query: String) {
            _query.value = query
        }

        /** Runs the current query again after an error. */
        fun retry() {
            retries.value++
        }

        private suspend fun search(query: String): SearchState =
            try {
                catalog.search(query).let { tiles ->
                    if (tiles.isEmpty()) SearchState.Empty(query) else SearchState.Results(tiles)
                }
            } catch (e: DataException) {
                SearchState.Error(e.error)
            }

        companion object {
            const val MIN_QUERY_LENGTH = 2
            const val DEBOUNCE_MS = 300L
            private const val STOP_TIMEOUT_MS = 5_000L
        }
    }
