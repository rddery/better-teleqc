package ca.betterteleqc.tv.feature.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.FocusStyle
import ca.betterteleqc.tv.core.designsystem.RestoreFocus
import ca.betterteleqc.tv.core.designsystem.SkeletonBlock
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TeleQcPalette
import ca.betterteleqc.tv.core.designsystem.TileFormat
import ca.betterteleqc.tv.core.designsystem.TvSafeArea
import ca.betterteleqc.tv.core.designsystem.focusMemory
import ca.betterteleqc.tv.core.designsystem.rememberFocusMemory
import ca.betterteleqc.tv.core.model.Airing
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.LiveChannel
import ca.betterteleqc.tv.core.model.LiveSchedule
import ca.betterteleqc.tv.core.model.LoadState

private fun cardKey(channel: LiveChannel) = "live/${channel.scheduleSlug}"

private val CardFormat = TileFormat.Editorial

/** Two large channel cards. Stateless: [state] has one entry per channel. */
@Composable
fun LiveScreen(
    state: LiveState,
    onWatch: (LiveSchedule) -> Unit,
    onOpen: (Destination) -> Unit,
    onRetry: (LiveChannel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val memory = rememberFocusMemory()
    val firstReady = LiveChannel.entries.firstOrNull { state[it] != null && state[it] !is LoadState.Loading }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier.padding(horizontal = TvSafeArea.horizontal, vertical = TvSafeArea.vertical),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xxl),
                verticalAlignment = Alignment.Top,
            ) {
                LiveChannel.entries.forEach { channel ->
                    ChannelColumn(channel, state[channel] ?: LoadState.Loading, memory, onWatch, onOpen, onRetry)
                }
            }
        }
    }
    RestoreFocus(memory, ready = firstReady != null, fallbackKey = firstReady?.let(::cardKey))
}

@Composable
private fun ChannelColumn(
    channel: LiveChannel,
    state: LoadState<LiveSchedule>,
    memory: FocusMemory,
    onWatch: (LiveSchedule) -> Unit,
    onOpen: (Destination) -> Unit,
    onRetry: (LiveChannel) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        when (state) {
            LoadState.Loading -> LoadingCard(channel)
            is LoadState.Failed -> ErrorCard(channel, memory) { onRetry(channel) }
            is LoadState.Ready -> {
                val schedule = state.value
                ChannelCard(schedule, memory) { onWatch(schedule) }
                schedule.now.productSlug?.let { slug ->
                    ShowButton(channel, memory) { onOpen(Destination.Product(slug)) }
                }
            }
        }
    }
}

@Composable
private fun ChannelCard(
    schedule: LiveSchedule,
    memory: FocusMemory,
    onClick: () -> Unit,
) {
    LiveCard(schedule.channel, memory, onClick) {
        Column(Modifier.fillMaxSize().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            LiveBadge()
            Spacer(Modifier.weight(1f))
            Text(
                schedule.channel.displayName,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            NowPlaying(schedule.now)
            schedule.next?.let { next -> UpNext(next) }
        }
    }
}

@Composable
private fun NowPlaying(now: Airing) {
    Text(now.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    now.episodeTitle?.let {
        Text(
            it,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun UpNext(next: Airing) {
    val time = next.startsAt?.let { formatClock(it) }
    val text = if (time != null) stringResource(R.string.live_up_next, time, next.title) else next.title
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ErrorCard(
    channel: LiveChannel,
    memory: FocusMemory,
    onRetry: () -> Unit,
) {
    LiveCard(channel, memory, onRetry) {
        Column(
            Modifier.fillMaxSize().padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(channel.displayName, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
            Text(
                stringResource(R.string.live_error_title),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.live_error_retry),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun LiveCard(
    channel: LiveChannel,
    memory: FocusMemory,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    Card(
        onClick = onClick,
        shape = CardDefaults.shape(shape),
        scale = CardDefaults.scale(focusedScale = FocusStyle.CARD_SCALE),
        border =
            CardDefaults.border(
                focusedBorder = Border(BorderStroke(FocusStyle.borderWidth, TeleQcPalette.Focus), shape = shape),
            ),
        colors = CardDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier =
            Modifier
                .width(CardFormat.width)
                .aspectRatio(CardFormat.aspect)
                .focusMemory(memory, cardKey(channel))
                .testTag(LiveTestTags.card(channel)),
    ) {
        content()
    }
}

@Composable
private fun LoadingCard(channel: LiveChannel) {
    val label = stringResource(R.string.live_loading)
    SkeletonBlock(
        Modifier
            .width(CardFormat.width)
            .aspectRatio(CardFormat.aspect)
            .semantics { contentDescription = label }
            .testTag(LiveTestTags.loading(channel)),
    )
}

@Composable
private fun ShowButton(
    channel: LiveChannel,
    memory: FocusMemory,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        scale = ButtonDefaults.scale(focusedScale = FocusStyle.BUTTON_SCALE),
        modifier = Modifier.focusMemory(memory, cardKey(channel) + "/show").testTag(LiveTestTags.show(channel)),
    ) {
        Text(stringResource(R.string.live_view_show), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun LiveBadge() {
    Text(
        text = stringResource(R.string.live_badge),
        style = MaterialTheme.typography.labelSmall,
        color = TeleQcPalette.OnSurface,
        maxLines = 1,
        modifier =
            Modifier
                .background(TeleQcPalette.Live, MaterialTheme.shapes.extraSmall)
                .padding(horizontal = Spacing.s, vertical = 2.dp),
    )
}
