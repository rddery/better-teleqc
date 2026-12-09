package ca.betterteleqc.tv.feature.browse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import ca.betterteleqc.tv.core.data.catalog.CatalogRepository
import ca.betterteleqc.tv.core.data.ui.RefreshableLoad
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.ShowcaseContent
import ca.betterteleqc.tv.core.model.ShowcaseTab
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * What a section page shows: the page itself ([page]: banner, tabs, the featured tab's rails) and, when a
 * non-featured tab is selected ([selectedTab] = its slug, null for the featured tab), that tab's own content in
 * [tab] (null while the featured tab is selected).
 */
data class ShowcaseUiState(
    val page: LoadState<ShowcaseContent>,
    val selectedTab: String? = null,
    val tab: LoadState<ShowcaseContent>? = null,
)

/**
 * A tab loads only when it is chosen with the remote's centre key (click), not when focus passes over it, so
 * moving across the tab row does not fire a request per tab. The choice is kept in the [SavedStateHandle].
 */
@HiltViewModel
class ShowcaseViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val catalog: CatalogRepository,
    ) : ViewModel() {
        private val slug = savedStateHandle.toRoute<ShowcaseRoute>().slug
        private val page = RefreshableLoad(viewModelScope) { force -> catalog.showcase(slug, force) }
        private val request = MutableStateFlow(TabRequest(savedStateHandle.get<String>(TAB_KEY)))

        @OptIn(ExperimentalCoroutinesApi::class)
        private val tab: StateFlow<Pair<String, LoadState<ShowcaseContent>>?> =
            request
                .flatMapLatest { r ->
                    if (r.slug == null) flowOf(null) else catalog.showcase(r.slug, r.forceRefresh).map { r.slug to it }
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

        val state: StateFlow<ShowcaseUiState> =
            combine(page.state, request, tab) { page, request, tab ->
                // Until the newly chosen tab's first answer, a previous tab's content must not show under it.
                val loaded = tab?.takeIf { it.first == request.slug }?.second ?: LoadState.Loading
                ShowcaseUiState(page, request.slug, loaded.takeIf { request.slug != null })
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                ShowcaseUiState(LoadState.Loading, request.value.slug),
            )

        fun selectTab(tab: ShowcaseTab) {
            val chosen = if (tab.isFeatured) null else tab.slug
            savedStateHandle[TAB_KEY] = chosen
            request.value = TabRequest(chosen)
        }

        fun retry() = page.refresh()

        fun retryTab() = request.update { it.copy(forceRefresh = true, generation = it.generation + 1) }

        private data class TabRequest(
            val slug: String?,
            val forceRefresh: Boolean = false,
            val generation: Int = 0,
        )

        private companion object {
            const val TAB_KEY = "tab"
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
