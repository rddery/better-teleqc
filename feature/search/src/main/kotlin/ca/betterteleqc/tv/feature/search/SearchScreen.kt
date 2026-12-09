package ca.betterteleqc.tv.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.EmptyView
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.FocusStyle
import ca.betterteleqc.tv.core.designsystem.RestoreFocus
import ca.betterteleqc.tv.core.designsystem.SkeletonBlock
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TileCard
import ca.betterteleqc.tv.core.designsystem.TileFormat
import ca.betterteleqc.tv.core.designsystem.TvSafeArea
import ca.betterteleqc.tv.core.designsystem.focusMemory
import ca.betterteleqc.tv.core.designsystem.rememberFocusMemory
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.Tile

private val PosterFormat = TileFormat.Poster
private val ResultsGap = 10.dp
private val KeyboardToResults = 16.dp
private val QueryHeight = 44.dp
private const val SKELETON_COLUMNS = 4
private const val SKELETON_ROWS = 2

/**
 * Recherche: the on-screen keyboard on the left, results on the right. Stateless; [onQueryChange] receives the
 * whole new query on every key.
 */
@Composable
fun SearchScreen(
    query: String,
    results: SearchState,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onOpen: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val memory = rememberFocusMemory()
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Row(
            modifier =
                modifier
                    .fillMaxSize()
                    .padding(start = TvSafeArea.horizontal, top = Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(KeyboardToResults),
        ) {
            Column(Modifier.width(KeyboardWidth), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                QueryField(query)
                SearchKeyboard(query, onQueryChange, memory)
            }
            Box(Modifier.weight(1f).fillMaxSize()) {
                ResultsPane(results, memory, onRetry, onOpen)
            }
        }
    }
    // The results arriving must not pull focus away from the keyboard: only (re)restore when they are settled.
    RestoreFocus(memory, ready = results !is SearchState.Loading, fallbackKey = keyMemoryKey(FIRST_KEY))
}

@Composable
private fun QueryField(query: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(QueryHeight)
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small)
            .padding(horizontal = Spacing.m)
            .semantics(mergeDescendants = true) {}
            .testTag(SearchTestTags.QUERY),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (query.isEmpty()) {
            Text(
                stringResource(R.string.search_placeholder),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        } else {
            Text(query, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Clip)
        }
    }
}

@Composable
private fun ResultsPane(
    results: SearchState,
    memory: FocusMemory,
    onRetry: () -> Unit,
    onOpen: (Destination) -> Unit,
) {
    when (results) {
        SearchState.Idle -> Message(stringResource(R.string.search_hint))
        SearchState.Loading -> LoadingGrid()
        is SearchState.Results -> ResultsGrid(results.tiles, memory, onOpen)
        is SearchState.Empty ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyView(stringResource(R.string.search_empty, results.query))
            }
        is SearchState.Error -> ErrorMessage(onRetry)
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ResultsGrid(
    tiles: List<Tile>,
    memory: FocusMemory,
    onOpen: (Destination) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.FixedSize(PosterFormat.width),
        contentPadding = PaddingValues(start = 6.dp, top = Spacing.m, end = Spacing.xl, bottom = TvSafeArea.vertical),
        horizontalArrangement = Arrangement.spacedBy(ResultsGap),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
        modifier = Modifier.fillMaxSize().focusRestorer().testTag(SearchTestTags.RESULTS),
    ) {
        items(tiles, key = { it.id }) { tile ->
            TileCard(
                tile = tile,
                format = PosterFormat,
                onClick = { onOpen(tile.destination) },
                modifier = Modifier.focusMemory(memory, "result/${tile.id}").testTag(SearchTestTags.result(tile.id)),
            )
        }
    }
}

@Composable
private fun LoadingGrid() {
    val label = stringResource(R.string.search_loading)
    Column(
        Modifier.padding(start = 6.dp, top = Spacing.m).semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        repeat(SKELETON_ROWS) {
            Row(horizontalArrangement = Arrangement.spacedBy(ResultsGap)) {
                repeat(SKELETON_COLUMNS) { SkeletonBlock(Modifier.size(PosterFormat.width, PosterFormat.height)) }
            }
        }
    }
}

/** Not the full-screen error view: that one grabs focus, and the keyboard must keep it while typing. */
@Composable
private fun ErrorMessage(onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.l, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.search_error_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.search_error_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = ErrorWidth),
        )
        Button(
            onClick = onRetry,
            scale = ButtonDefaults.scale(focusedScale = FocusStyle.BUTTON_SCALE),
            modifier = Modifier.testTag(SearchTestTags.RETRY),
        ) {
            Text(stringResource(R.string.search_retry))
        }
    }
}

private val ErrorWidth = 360.dp
