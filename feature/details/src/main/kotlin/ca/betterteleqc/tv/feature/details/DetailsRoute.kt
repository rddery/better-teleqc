package ca.betterteleqc.tv.feature.details

import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import ca.betterteleqc.tv.core.model.Destination
import kotlinx.serialization.Serializable

/** Show or film page. */
@Serializable
data class DetailsRoute(
    val slug: String,
)

fun NavGraphBuilder.detailsScreen(onOpen: (Destination) -> Unit) {
    composable<DetailsRoute> {
        val viewModel: DetailsViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        DetailsScreen(
            state = state,
            onOpen = onOpen,
            onToggleFavorite = viewModel::toggleFavorite,
            onSelectSeason = viewModel::selectSeason,
            onRetry = viewModel::retry,
            onRetryEpisodes = viewModel::retryEpisodes,
        )
    }
}
