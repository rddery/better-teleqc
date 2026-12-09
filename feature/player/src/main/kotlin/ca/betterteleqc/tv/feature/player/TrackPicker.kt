package ca.betterteleqc.tv.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TeleQcPalette
import ca.betterteleqc.tv.core.model.QualityCap

private val PanelWidth = 360.dp
private const val SCRIM_ALPHA = 0.6f
private const val SELECTED_ALPHA = 0.2f

/**
 * Right-hand panel over a scrim: subtitles, audio (only with several tracks) and quality. A choice is sent at
 * once and the panel stays open; Back (handled by the caller) closes it.
 */
@Composable
internal fun TrackPicker(
    tracks: TrackMenu,
    onAction: (PlayerAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val initial = remember { FocusRequester() }
    Box(modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA)).testTag(PlayerTestTags.PICKER)) {
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(PanelWidth)
                .background(TeleQcPalette.Surface)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.l, vertical = TvPanelVertical),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            SubtitleOptions(tracks, initial, onAction)
            if (tracks.audio.size > 1) AudioOptions(tracks.audio, onAction)
            QualityOptions(tracks.quality, onAction)
        }
    }
    LaunchedEffect(Unit) { initial.requestFocus() }
}

@Composable
private fun SubtitleOptions(
    tracks: TrackMenu,
    initial: FocusRequester,
    onAction: (PlayerAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        val noneSelected = tracks.subtitles.none { it.selected }
        Section(stringResource(R.string.player_picker_subtitles))
        Option(
            label = stringResource(R.string.player_picker_subtitles_off),
            selected = noneSelected,
            badge = null,
            onClick = { onAction(PlayerAction.SelectSubtitles(null)) },
            modifier = Modifier.optionFocus(noneSelected, initial).testTag(PlayerTestTags.SUBTITLES_OFF),
        )
        tracks.subtitles.forEach { option ->
            Option(
                label = option.label,
                selected = option.selected,
                badge = if (option.isAccessibility) stringResource(R.string.player_badge_cc) else null,
                onClick = { onAction(PlayerAction.SelectSubtitles(option.id)) },
                modifier = Modifier.optionFocus(option.selected, initial).testTag(PlayerTestTags.subtitle(option.id)),
            )
        }
    }
}

@Composable
private fun AudioOptions(
    audio: List<TrackOption>,
    onAction: (PlayerAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Section(stringResource(R.string.player_picker_audio))
        audio.forEach { option ->
            Option(
                label = option.label,
                selected = option.selected,
                badge = if (option.isAccessibility) stringResource(R.string.player_badge_ad) else null,
                onClick = { onAction(PlayerAction.SelectAudio(option.id)) },
                modifier = Modifier.testTag(PlayerTestTags.audio(option.id)),
            )
        }
    }
}

@Composable
private fun QualityOptions(
    current: QualityCap,
    onAction: (PlayerAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Section(stringResource(R.string.player_picker_quality))
        QualityCap.entries.forEach { cap ->
            Option(
                label = cap.label(),
                selected = current == cap,
                badge = null,
                onClick = { onAction(PlayerAction.SelectQuality(cap)) },
                modifier = Modifier.testTag(PlayerTestTags.quality(cap)),
            )
        }
    }
}

private val TvPanelVertical = 27.dp

/** Focus lands on the selected subtitle option, or on "Désactivés" when none is selected. */
private fun Modifier.optionFocus(
    isInitial: Boolean,
    requester: FocusRequester,
): Modifier = if (isInitial) focusRequester(requester) else this

@Composable
@ReadOnlyComposable
private fun QualityCap.label(): String =
    stringResource(
        when (this) {
            QualityCap.Auto -> R.string.player_quality_auto
            QualityCap.Max720p -> R.string.player_quality_720
            QualityCap.Max480p -> R.string.player_quality_480
        },
    )

@Composable
private fun Section(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = TeleQcPalette.OnSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.s, bottom = Spacing.xs),
    )
}

@Composable
private fun Option(
    label: String,
    selected: Boolean,
    badge: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        shape = SelectableSurfaceDefaults.shape(MaterialTheme.shapes.medium),
        colors =
            SelectableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = TeleQcPalette.OnSurface,
                focusedContainerColor = TeleQcPalette.Focus,
                focusedContentColor = TeleQcPalette.Background,
                selectedContainerColor = TeleQcPalette.Accent.copy(alpha = SELECTED_ALPHA),
                selectedContentColor = TeleQcPalette.Accent,
                focusedSelectedContainerColor = TeleQcPalette.Focus,
                focusedSelectedContentColor = TeleQcPalette.Background,
            ),
        scale = SelectableSurfaceDefaults.scale(focusedScale = 1f),
        modifier = modifier.fillMaxWidth().semantics { this.selected = selected },
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Box(Modifier.size(CheckSize)) {
                if (selected) Icon(PlayerIcons.Check, contentDescription = null, modifier = Modifier.size(CheckSize))
            }
            Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, modifier = Modifier.weight(1f))
            badge?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
        }
    }
}

private val CheckSize = 20.dp
