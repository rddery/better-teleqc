package ca.betterteleqc.tv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.LoadState

/**
 * Draws a screen's [LoadState]: [loading] (skeleton) first, an [ErrorView] with a retry button if nothing could
 * be loaded, else [content]. Content loaded from the cache stays on screen when a refresh fails, with a small
 * "offline" notice.
 */
@Composable
fun <T> LoadStateContent(
    state: LoadState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    loading: @Composable () -> Unit = { SkeletonRails() },
    content: @Composable (T) -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        when (state) {
            LoadState.Loading -> loading()
            is LoadState.Failed -> ErrorView(state.error, onRetry, Modifier.align(Alignment.Center))
            is LoadState.Ready -> {
                content(state.value)
                if (state.refreshError != null) StaleNotice(Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

/** Full-screen error with a focused retry button (the only thing to do on this screen). */
@Composable
fun ErrorView(
    error: DataError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (title, message) = error.texts()
    val retry = remember { FocusRequester() }
    Column(
        modifier = modifier.widthIn(max = MessageWidth).padding(Spacing.xl).testTag(StateTestTags.ERROR),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(
            message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onRetry,
            scale = ButtonDefaults.scale(focusedScale = FocusStyle.BUTTON_SCALE),
            modifier = Modifier.focusRequester(retry).testTag(StateTestTags.RETRY),
        ) {
            Text(stringResource(R.string.ds_retry))
        }
    }
    LaunchedEffect(error) { retry.requestFocus() }
}

/** Nothing to show (empty search, empty collection): a title and an explanation, centred. */
@Composable
fun EmptyView(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
) {
    Column(
        modifier = modifier.widthIn(max = MessageWidth).padding(Spacing.xl).testTag(StateTestTags.EMPTY),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        message?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Shown over cached content when the refresh failed. */
@Composable
fun StaleNotice(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.ds_stale_notice),
        style = MaterialTheme.typography.labelMedium,
        modifier =
            modifier
                .padding(horizontal = TvSafeArea.horizontal, vertical = TvSafeArea.vertical)
                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
                .padding(horizontal = Spacing.m, vertical = Spacing.xs)
                .testTag(StateTestTags.STALE),
    )
}

/**
 * Static placeholder rails while the first load runs. Deliberately not animated: no wasted frames on 1 GB
 * sticks, and Compose tests never wait on an infinite animation.
 */
@Composable
fun SkeletonRails(
    modifier: Modifier = Modifier,
    rows: Int = 3,
    format: TileFormat = TileFormat.Landscape,
) {
    val label = stringResource(R.string.ds_loading)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = TvSafeArea.vertical)
                .semantics { contentDescription = label }
                .testTag(StateTestTags.LOADING),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        repeat(rows) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                SkeletonBlock(Modifier.padding(horizontal = TvSafeArea.horizontal).width(180.dp).height(20.dp))
                Row(
                    modifier = Modifier.padding(horizontal = TvSafeArea.horizontal),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
                ) {
                    repeat(SKELETON_CARDS) {
                        SkeletonBlock(Modifier.size(format.width, format.height))
                    }
                }
            }
        }
    }
}

/** Placeholder shape; `surfaceVariant` so it shows on screens drawn on `surface` (tv-material's default). */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium))
}

object StateTestTags {
    const val ERROR = "state_error"
    const val RETRY = "state_retry"
    const val EMPTY = "state_empty"
    const val STALE = "state_stale"
    const val LOADING = "state_loading"
}

@Composable
private fun DataError.texts(): Pair<String, String> =
    when (this) {
        DataError.Network ->
            stringResource(R.string.ds_error_network_title) to stringResource(R.string.ds_error_network_message)
        DataError.NotFound ->
            stringResource(R.string.ds_error_not_found_title) to stringResource(R.string.ds_error_not_found_message)
        is DataError.Server ->
            stringResource(R.string.ds_error_server_title) to stringResource(R.string.ds_error_server_message, httpCode)
        DataError.Parse ->
            stringResource(R.string.ds_error_parse_title) to stringResource(R.string.ds_error_parse_message)
    }

private val MessageWidth = 560.dp
private const val SKELETON_CARDS = 5
