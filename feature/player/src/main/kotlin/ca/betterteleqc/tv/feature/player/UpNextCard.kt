package ca.betterteleqc.tv.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.RemoteImage
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TeleQcPalette
import ca.betterteleqc.tv.core.designsystem.TvSafeArea

private val CardWidth = 400.dp
private val ThumbWidth = 144.dp

/** The "Épisode suivant" card, bottom-right over the video; "Regarder maintenant" takes focus when it appears. */
@Composable
internal fun UpNextCard(
    upNext: UpNext,
    bottomInset: Dp,
    watchFocus: FocusRequester,
    onAction: (PlayerAction) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().padding(horizontal = TvSafeArea.horizontal), contentAlignment = Alignment.BottomEnd) {
        Column(
            Modifier
                .padding(bottom = bottomInset)
                .width(CardWidth)
                .background(TeleQcPalette.Surface, MaterialTheme.shapes.large)
                .padding(Spacing.l)
                .onFocusChanged { onFocusChange(it.hasFocus) }
                .testTag(PlayerTestTags.UP_NEXT),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            UpNextSummary(upNext)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                ControlButton(
                    label = stringResource(R.string.player_up_next_play),
                    icon = PlayerIcons.Play,
                    onClick = { onAction(PlayerAction.PlayNextNow) },
                    modifier = Modifier.focusRequester(watchFocus).testTag(PlayerTestTags.UP_NEXT_PLAY),
                )
                ControlButton(
                    label = stringResource(R.string.player_up_next_cancel),
                    icon = null,
                    onClick = { onAction(PlayerAction.DismissUpNext) },
                    modifier = Modifier.testTag(PlayerTestTags.UP_NEXT_DISMISS),
                )
            }
        }
    }
}

private const val THUMB_ASPECT = 16f / 9f

@Composable
private fun UpNextSummary(upNext: UpNext) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        RemoteImage(
            url = upNext.imageUrl,
            contentDescription = null,
            modifier = Modifier.width(ThumbWidth).aspectRatio(THUMB_ASPECT).clip(MaterialTheme.shapes.medium),
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                stringResource(R.string.player_up_next_label),
                style = MaterialTheme.typography.labelMedium,
                color = TeleQcPalette.Accent,
            )
            Text(
                upNext.title,
                style = MaterialTheme.typography.titleMedium,
                color = TeleQcPalette.OnSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            upNext.subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = TeleQcPalette.OnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            upNext.countdownSeconds?.let {
                Text(
                    stringResource(R.string.player_up_next_countdown, it),
                    style = MaterialTheme.typography.labelLarge,
                    color = TeleQcPalette.OnSurface,
                    modifier = Modifier.testTag(PlayerTestTags.UP_NEXT_COUNTDOWN),
                )
            }
        }
    }
}
