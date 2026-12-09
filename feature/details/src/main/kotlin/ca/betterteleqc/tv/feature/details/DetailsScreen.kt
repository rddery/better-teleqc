package ca.betterteleqc.tv.feature.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.LoadStateContent
import ca.betterteleqc.tv.core.designsystem.RestoreFocus
import ca.betterteleqc.tv.core.designsystem.SkeletonBlock
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TileRail
import ca.betterteleqc.tv.core.designsystem.TvSafeArea
import ca.betterteleqc.tv.core.designsystem.bringIntoViewOnFocus
import ca.betterteleqc.tv.core.designsystem.rememberFocusMemory
import ca.betterteleqc.tv.core.model.Credit
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.LoadState

/**
 * Show or film page. Stateless: [onOpen] receives `Destination.Play` for the play, resume and episode buttons and
 * the destination of a recommended tile. Focus starts on the play button and comes back to the used item.
 */
@Composable
fun DetailsScreen(
    state: LoadState<DetailsContent>,
    onOpen: (Destination) -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectSeason: (Int) -> Unit,
    onRetry: () -> Unit,
    onRetryEpisodes: () -> Unit,
    modifier: Modifier = Modifier,
    memory: FocusMemory = rememberFocusMemory(),
) {
    Surface(modifier.fillMaxSize()) {
        LoadStateContent(state, onRetry, loading = { DetailsSkeleton() }) { content ->
            DetailsBody(content, memory, onOpen, onToggleFavorite, onSelectSeason, onRetryEpisodes)
        }
    }
}

@Composable
private fun DetailsBody(
    content: DetailsContent,
    memory: FocusMemory,
    onOpen: (Destination) -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectSeason: (Int) -> Unit,
    onRetryEpisodes: () -> Unit,
) {
    val product = content.product
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag(DetailsTags.PAGE),
        contentPadding = PaddingValues(bottom = TvSafeArea.vertical),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item(key = "header") {
            DetailsHeader(
                content = content,
                memory = memory,
                onPlay = { onOpen(Destination.Play(it)) },
                onToggleFavorite = onToggleFavorite,
                modifier = Modifier.fillParentMaxHeight(HEADER_FRACTION),
            )
        }
        if (content.selectedSeason != null) {
            if (product.seasons.size >= 2) {
                item(key = "seasons") {
                    SeasonsRow(product.seasons, content.selectedSeason, memory, onSelectSeason)
                }
            }
            item(key = "episodes") {
                EpisodesSection(content.episodes, memory, { onOpen(it.destination) }, onRetryEpisodes)
            }
        }
        if (product.info.credits.isNotEmpty()) {
            item(key = "credits") { Credits(product.info.credits) }
        }
        product.recommendations?.let { rail ->
            item(key = "recommendations") {
                TileRail(
                    rail = rail,
                    onTileClick = { onOpen(it.destination) },
                    onSeeAll = { onOpen(it) },
                    modifier = Modifier.bringIntoViewOnFocus(),
                    focusMemory = memory,
                )
            }
        }
    }
    val fallback = if (content.primary != null) DetailsKeys.PLAY else DetailsKeys.FAVORITE
    RestoreFocus(memory, ready = true, fallbackKey = fallback)
}

@Composable
private fun Credits(credits: List<Credit>) {
    Column(
        modifier = Modifier.padding(horizontal = TvSafeArea.horizontal).testTag(DetailsTags.CREDITS),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        credits.forEach { credit ->
            Text(
                text = stringResource(R.string.details_credit, credit.label, credit.value),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Placeholder while the product loads: the backdrop area and one row of episodes. */
@Composable
private fun DetailsSkeleton() {
    Column(Modifier.fillMaxSize().testTag(DetailsTags.LOADING)) {
        SkeletonBlock(Modifier.fillMaxWidth().weight(HEADER_FRACTION))
        EpisodesSkeleton(Modifier.weight(1f - HEADER_FRACTION))
    }
}

/** Keys for focus memory and test tags. */
object DetailsKeys {
    const val PLAY = "details/play"
    const val FAVORITE = "details/favorite"

    fun season(number: Int) = "details/season/$number"

    fun episode(id: String) = "details/episode/$id"
}

object DetailsTags {
    const val PAGE = "details_page"
    const val CREDITS = "details_credits"
    const val META = "details_meta"
    const val SEASONS = "details_seasons"
    const val EPISODES = "details_episodes"
    const val LOADING = "details_loading"
    const val EPISODES_LOADING = "details_episodes_loading"
    const val EPISODES_ERROR = "details_episodes_error"
    const val EPISODES_RETRY = "details_episodes_retry"
    const val EPISODES_EMPTY = "details_episodes_empty"
}

private const val HEADER_FRACTION = 0.6f
