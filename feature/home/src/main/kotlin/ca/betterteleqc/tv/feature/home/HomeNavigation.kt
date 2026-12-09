package ca.betterteleqc.tv.feature.home

import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import ca.betterteleqc.tv.core.model.Destination

fun NavGraphBuilder.homeScreen(onOpen: (Destination) -> Unit) {
    composable<HomeRoute> {
        val viewModel: HomeViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        HomeScreen(state = state, onOpen = onOpen, onRetry = viewModel::retry)
    }
}
