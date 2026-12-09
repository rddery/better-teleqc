package ca.betterteleqc.tv.feature.browse

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ca.betterteleqc.tv.core.designsystem.EmptyView
import ca.betterteleqc.tv.core.designsystem.LoadStateContent
import ca.betterteleqc.tv.core.designsystem.RailKeys
import ca.betterteleqc.tv.core.designsystem.RestoreFocus
import ca.betterteleqc.tv.core.designsystem.rememberFocusMemory
import ca.betterteleqc.tv.core.model.BrowseContent
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.LoadState

/** Parcourir: sections and collections as rails. Stateless; [BrowseViewModel] feeds it. */
@Composable
fun BrowseScreen(
    state: LoadState<BrowseContent>,
    onOpen: (Destination) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val memory = rememberFocusMemory()
    LoadStateContent(state, onRetry, modifier) { content ->
        val rails = content.rails.filter { it.tiles.isNotEmpty() }
        if (rails.isEmpty()) {
            EmptyView(
                title = stringResource(R.string.browse_empty_title),
                message = stringResource(R.string.browse_empty_message),
            )
        } else {
            RailsList(rails, onOpen, memory)
        }
    }
    val ready = (state as? LoadState.Ready)?.value
    if (ready != null) {
        RestoreFocus(
            memory = memory,
            ready = true,
            fallbackKey = ready.rails.firstOrNull { it.tiles.isNotEmpty() }?.let(RailKeys::first),
        )
    }
}
