package ca.betterteleqc.tv.feature.browse

import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import ca.betterteleqc.tv.core.model.Destination

fun NavGraphBuilder.browseScreen(onOpen: (Destination) -> Unit) {
    composable<BrowseRoute> {
        val viewModel: BrowseViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        BrowseScreen(state = state, onOpen = onOpen, onRetry = viewModel::retry)
    }
}

fun NavGraphBuilder.showcaseScreen(onOpen: (Destination) -> Unit) {
    composable<ShowcaseRoute> {
        val viewModel: ShowcaseViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        ShowcaseScreen(
            state = state,
            onOpen = onOpen,
            onSelectTab = viewModel::selectTab,
            onRetry = viewModel::retry,
            onRetryTab = viewModel::retryTab,
        )
    }
}

fun NavGraphBuilder.productSetScreen(onOpen: (Destination) -> Unit) {
    composable<ProductSetRoute> {
        val viewModel: ProductSetViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        ProductSetScreen(
            state = state,
            onOpen = onOpen,
            onRetry = viewModel::retry,
            onLoadMore = viewModel::loadMore,
            onRetryLoadMore = viewModel::retryLoadMore,
        )
    }
}
