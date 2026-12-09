package ca.betterteleqc.tv.feature.search

import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import ca.betterteleqc.tv.core.model.Destination
import kotlinx.serialization.Serializable

/** "Recherche". */
@Serializable
data object SearchRoute

fun NavGraphBuilder.searchScreen(onOpen: (Destination) -> Unit) {
    composable<SearchRoute> {
        val viewModel: SearchViewModel = hiltViewModel()
        val query by viewModel.query.collectAsStateWithLifecycle()
        val results by viewModel.results.collectAsStateWithLifecycle()
        SearchScreen(
            query = query,
            results = results,
            onQueryChange = viewModel::onQueryChange,
            onRetry = viewModel::retry,
            onOpen = onOpen,
        )
    }
}
