package ca.betterteleqc.tv.feature.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.FocusStyle
import ca.betterteleqc.tv.core.designsystem.SkeletonBlock
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TileCard
import ca.betterteleqc.tv.core.designsystem.TileFormat
import ca.betterteleqc.tv.core.designsystem.TvSafeArea
import ca.betterteleqc.tv.core.designsystem.bringIntoViewOnFocus
import ca.betterteleqc.tv.core.designsystem.focusMemory
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.Season
import ca.betterteleqc.tv.core.model.Tile

/** One button per season; the selected one is filled. Selection changes on click, not on focus. */
@Composable
internal fun SeasonsRow(
    seasons: List<Season>,
    selectedSeason: Int?,
    memory: FocusMemory,
    onSelect: (Int) -> Unit,
) {
    LazyRow(
        state = rememberLazyListState(),
        contentPadding = TvSafeArea.rowPadding,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        modifier = Modifier.focusRestorer().testTag(DetailsTags.SEASONS),
    ) {
        items(seasons, key = { it.number }) { season ->
            val isSelected = season.number == selectedSeason
            val key = DetailsKeys.season(season.number)
            val modifier = Modifier.focusMemory(memory, key).testTag(key).semantics { selected = isSelected }
            val label = @Composable {
                Text(
                    season.title.ifBlank { stringResource(R.string.details_season, season.number) },
                )
            }
            val scale = ButtonDefaults.scale(focusedScale = FocusStyle.BUTTON_SCALE)
            if (isSelected) {
                Button(onClick = { onSelect(season.number) }, scale = scale, modifier = modifier) { label() }
            } else {
                OutlinedButton(onClick = { onSelect(season.number) }, scale = scale, modifier = modifier) { label() }
            }
        }
    }
}

/** The episodes of the selected season: a rail of landscape cards, or its loading, error or empty state. */
@Composable
internal fun EpisodesSection(
    episodes: LoadState<List<Tile>>?,
    memory: FocusMemory,
    onOpen: (Tile) -> Unit,
    onRetry: () -> Unit,
) {
    Column(Modifier.bringIntoViewOnFocus(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(
            text = stringResource(R.string.details_episodes),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = TvSafeArea.horizontal),
        )
        when (episodes) {
            null, LoadState.Loading -> EpisodesSkeleton()
            is LoadState.Failed -> EpisodesError(onRetry)
            is LoadState.Ready ->
                if (episodes.value.isEmpty()) EpisodesEmpty() else EpisodeRail(episodes.value, memory, onOpen)
        }
    }
}

@Composable
private fun EpisodeRail(
    episodes: List<Tile>,
    memory: FocusMemory,
    onOpen: (Tile) -> Unit,
) {
    LazyRow(
        state = rememberLazyListState(),
        contentPadding = TvSafeArea.rowPadding,
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        modifier = Modifier.focusRestorer().testTag(DetailsTags.EPISODES),
    ) {
        items(episodes, key = { it.id }) { tile ->
            val key = DetailsKeys.episode(tile.id)
            TileCard(
                tile = tile,
                format = TileFormat.Landscape,
                onClick = { onOpen(tile) },
                modifier = Modifier.focusMemory(memory, key).testTag(key),
            )
        }
    }
}

@Composable
internal fun EpisodesSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier =
            modifier
                .padding(
                    horizontal = TvSafeArea.horizontal,
                    vertical = Spacing.m,
                ).testTag(DetailsTags.EPISODES_LOADING),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        repeat(
            SKELETON_CARDS,
        ) { SkeletonBlock(Modifier.size(TileFormat.Landscape.width, TileFormat.Landscape.height)) }
    }
}

@Composable
private fun EpisodesError(onRetry: () -> Unit) {
    Row(
        modifier =
            Modifier
                .padding(
                    horizontal = TvSafeArea.horizontal,
                    vertical = Spacing.m,
                ).testTag(DetailsTags.EPISODES_ERROR),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.details_episodes_error),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = onRetry,
            scale = ButtonDefaults.scale(focusedScale = FocusStyle.BUTTON_SCALE),
            modifier = Modifier.testTag(DetailsTags.EPISODES_RETRY),
        ) {
            Text(stringResource(R.string.details_retry))
        }
    }
}

@Composable
private fun EpisodesEmpty() {
    Text(
        text = stringResource(R.string.details_episodes_empty),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .padding(
                    horizontal = TvSafeArea.horizontal,
                    vertical = Spacing.m,
                ).testTag(DetailsTags.EPISODES_EMPTY),
    )
}

private const val SKELETON_CARDS = 4
