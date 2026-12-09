package ca.betterteleqc.tv.feature.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.EmptyView
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.FocusStyle
import ca.betterteleqc.tv.core.designsystem.LoadStateContent
import ca.betterteleqc.tv.core.designsystem.RestoreFocus
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TileCard
import ca.betterteleqc.tv.core.designsystem.TileFormat
import ca.betterteleqc.tv.core.designsystem.TvSafeArea
import ca.betterteleqc.tv.core.designsystem.focusMemory
import ca.betterteleqc.tv.core.designsystem.rememberFocusMemory
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.LoadState

/** Cards per row: 4 landscape cards plus gaps fill the 864 dp inside the safe area. */
internal const val GRID_COLUMNS = 4

/** The next page is requested when focus gets this close (in rows) to the end of what is loaded. */
private const val PREFETCH_ROWS = 2

/**
 * A collection as a grid, paged: more tiles are fetched while the viewer nears the bottom. Stateless;
 * [ProductSetViewModel] feeds it.
 */
@Composable
fun ProductSetScreen(
    state: LoadState<ProductSetUi>,
    onOpen: (Destination) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onRetryLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val memory = rememberFocusMemory()
    LoadStateContent(state, onRetry, modifier) { ui ->
        if (ui.tiles.isEmpty()) {
            EmptyView(title = ui.title.ifBlank { stringResource(R.string.productset_empty_title) })
        } else {
            ProductSetGrid(ui, onOpen, onLoadMore, onRetryLoadMore, memory)
        }
    }
    val first = (state as? LoadState.Ready)?.value?.tiles?.firstOrNull()
    if (first != null) {
        RestoreFocus(memory, ready = true, fallbackKey = ProductSetTestTags.card(0, first))
    }
}

@Composable
private fun ProductSetGrid(
    ui: ProductSetUi,
    onOpen: (Destination) -> Unit,
    onLoadMore: () -> Unit,
    onRetryLoadMore: () -> Unit,
    memory: FocusMemory,
) {
    val prefetchFrom = ui.tiles.size - GRID_COLUMNS * PREFETCH_ROWS
    LazyVerticalGrid(
        columns = GridCells.Fixed(GRID_COLUMNS),
        state = rememberLazyGridState(),
        contentPadding =
            PaddingValues(
                start = TvSafeArea.horizontal,
                end = TvSafeArea.horizontal,
                top = TvSafeArea.vertical,
                bottom = TvSafeArea.vertical,
            ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
        modifier = Modifier.fillMaxSize().focusRestorer().testTag(ProductSetTestTags.GRID),
    ) {
        item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = ui.title,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(bottom = Spacing.s).testTag(ProductSetTestTags.TITLE),
            )
        }
        itemsIndexed(ui.tiles, key = { index, tile -> ProductSetTestTags.card(index, tile) }) { index, tile ->
            val key = ProductSetTestTags.card(index, tile)
            TileCard(
                tile = tile,
                format = TileFormat.Landscape,
                onClick = { onOpen(tile.destination) },
                modifier =
                    Modifier
                        .focusMemory(memory, key)
                        .onFocusChanged { if (it.hasFocus && index >= prefetchFrom) onLoadMore() }
                        .testTag(key),
            )
        }
        footer(ui, onRetryLoadMore)
    }
}

private fun LazyGridScope.footer(
    ui: ProductSetUi,
    onRetryLoadMore: () -> Unit,
) {
    if (ui.loadMoreError == null && !ui.isLoadingMore) return
    item(key = "footer", span = { GridItemSpan(maxLineSpan) }) {
        Box(Modifier.fillMaxWidth().padding(vertical = Spacing.l), contentAlignment = Alignment.Center) {
            if (ui.loadMoreError != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.m),
                    modifier = Modifier.testTag(ProductSetTestTags.LOAD_MORE_ERROR),
                ) {
                    Text(
                        text = stringResource(R.string.productset_load_more_error),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onRetryLoadMore,
                        scale = ButtonDefaults.scale(focusedScale = FocusStyle.BUTTON_SCALE),
                        modifier = Modifier.testTag(ProductSetTestTags.RETRY_MORE),
                    ) {
                        Text(stringResource(R.string.productset_retry))
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.productset_loading_more),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(ProductSetTestTags.LOADING_MORE),
                )
            }
        }
    }
}
