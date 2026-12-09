package ca.betterteleqc.tv.feature.live

import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.LiveSchedule
import kotlinx.serialization.Serializable

/** "En direct": the two live channels. */
@Serializable
data object LiveRoute

fun NavGraphBuilder.liveScreen(
    onWatch: (LiveSchedule) -> Unit,
    onOpen: (Destination) -> Unit,
) {
    composable<LiveRoute> {
        val viewModel: LiveViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        LiveScreen(state = state, onWatch = onWatch, onOpen = onOpen, onRetry = viewModel::retry)
    }
}
