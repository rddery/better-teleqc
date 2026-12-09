package ca.betterteleqc.tv.feature.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ca.betterteleqc.tv.core.data.catalog.CatalogRepository
import ca.betterteleqc.tv.core.data.ui.RefreshableLoad
import ca.betterteleqc.tv.core.model.BrowseContent
import ca.betterteleqc.tv.core.model.LoadState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class BrowseViewModel
    @Inject
    constructor(
        catalog: CatalogRepository,
    ) : ViewModel() {
        private val load = RefreshableLoad(viewModelScope) { force -> catalog.browse(force) }

        val state: StateFlow<LoadState<BrowseContent>> = load.state

        fun retry() = load.refresh()
    }
