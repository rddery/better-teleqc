package ca.betterteleqc.tv.feature.player

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.FocusStyle
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TeleQcPalette
import ca.betterteleqc.tv.core.designsystem.TvSafeArea

private val ScrimHeight = 150.dp
private val IconSize = 24.dp
private val LiveBadgeColor = TeleQcPalette.Live

/** Title block on a top scrim, then the bar and the buttons on a bottom scrim. */
@Composable
internal fun ControlsOverlay(
    state: PlayerUiState,
    focus: ControlFocus,
    seekEnabled: Boolean,
    onAction: (PlayerAction) -> Unit,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().testTag(PlayerTestTags.CONTROLS)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(ScrimHeight)
                .background(Brush.verticalGradient(listOf(TeleQcPalette.Scrim, Color.Transparent))),
        )
        TitleBlock(state, Modifier.align(Alignment.TopStart))
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, TeleQcPalette.Scrim)))
                .padding(horizontal = TvSafeArea.horizontal, vertical = TvSafeArea.vertical)
                .padding(top = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            if (!state.info.isLive) {
                SeekBar(
                    playback = state.playback,
                    adBreaks = state.timeline.adBreaks,
                    enabled = seekEnabled,
                    onAction = onAction,
                    focusRequester = focus.seekBar,
                )
            }
            ButtonsRow(state, focus, seekEnabled, onAction, onOpenPicker)
        }
    }
}

@Composable
private fun TitleBlock(
    state: PlayerUiState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.padding(horizontal = TvSafeArea.horizontal, vertical = TvSafeArea.vertical),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        state.info.title?.let {
            Text(
                it,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        state.info.subtitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.titleMedium,
                color = TeleQcPalette.OnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            if (state.info.isLive) {
                Pill(stringResource(R.string.player_live), LiveBadgeColor, Color.White, PlayerTestTags.LIVE_BADGE)
            }
            if (state.timeline.inAd) {
                Pill(
                    stringResource(R.string.player_ad),
                    TeleQcPalette.SurfaceVariant,
                    Color.White,
                    PlayerTestTags.AD_LABEL,
                )
            }
        }
    }
}

@Composable
private fun Pill(
    text: String,
    background: Color,
    content: Color,
    tag: String,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = content,
        modifier =
            Modifier
                .background(background, MaterialTheme.shapes.small)
                .padding(horizontal = Spacing.m, vertical = Spacing.xs)
                .testTag(tag),
    )
}

@Composable
private fun ButtonsRow(
    state: PlayerUiState,
    focus: ControlFocus,
    seekEnabled: Boolean,
    onAction: (PlayerAction) -> Unit,
    onOpenPicker: () -> Unit,
) {
    val playing = state.playback.isPlaying
    Row(Modifier.padding(horizontal = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        ControlButton(
            label = stringResource(if (playing) R.string.player_pause else R.string.player_play),
            icon = if (playing) PlayerIcons.Pause else PlayerIcons.Play,
            onClick = { onAction(PlayerAction.PlayPause) },
            modifier = Modifier.focusRequester(focus.playPause).testTag(PlayerTestTags.PLAY_PAUSE),
        )
        if (seekEnabled && !state.info.isLive) {
            ControlButton(
                label = stringResource(R.string.player_rewind_10),
                icon = PlayerIcons.Rewind,
                onClick = { onAction(PlayerAction.SeekBy(-SEEK_STEP_MS)) },
                modifier = Modifier.testTag(PlayerTestTags.REWIND),
            )
            ControlButton(
                label = stringResource(R.string.player_forward_10),
                icon = PlayerIcons.Forward,
                onClick = { onAction(PlayerAction.SeekBy(SEEK_STEP_MS)) },
                modifier = Modifier.testTag(PlayerTestTags.FORWARD),
            )
        }
        ControlButton(
            label = stringResource(R.string.player_tracks),
            icon = PlayerIcons.Captions,
            onClick = onOpenPicker,
            modifier = Modifier.focusRequester(focus.tracks).testTag(PlayerTestTags.TRACKS),
        )
        if (state.upNext != null) {
            ControlButton(
                label = stringResource(R.string.player_next_episode),
                icon = PlayerIcons.Next,
                onClick = { onAction(PlayerAction.PlayNextNow) },
                modifier = Modifier.testTag(PlayerTestTags.NEXT_EPISODE),
            )
        }
    }
}

/** A pill button with an icon and a label; white with dark content while focused. */
@Composable
internal fun ControlButton(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = ButtonDefaults.shape(MaterialTheme.shapes.large),
        colors =
            ButtonDefaults.colors(
                containerColor = TeleQcPalette.SurfaceVariant,
                contentColor = TeleQcPalette.OnSurface,
                focusedContainerColor = TeleQcPalette.Focus,
                focusedContentColor = TeleQcPalette.Background,
            ),
        scale = ButtonDefaults.scale(focusedScale = FocusStyle.BUTTON_SCALE),
        border =
            ButtonDefaults.border(
                focusedBorder = Border(BorderStroke(FocusStyle.borderWidth, TeleQcPalette.Focus)),
            ),
        contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(IconSize)) }
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
