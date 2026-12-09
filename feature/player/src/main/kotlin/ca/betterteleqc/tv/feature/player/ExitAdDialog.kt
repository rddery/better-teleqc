package ca.betterteleqc.tv.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TeleQcPalette

private val DialogWidth = 480.dp
private const val SCRIM_ALPHA = 0.75f

/** "Quitter pendant la publicité ?": "Continuer à regarder" has focus. */
@Composable
internal fun ExitAdDialog(
    onQuit: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keepWatching = remember { FocusRequester() }
    Box(
        modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA)).testTag(PlayerTestTags.EXIT_DIALOG),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .width(DialogWidth)
                .background(TeleQcPalette.Surface, MaterialTheme.shapes.large)
                .padding(Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            Text(
                stringResource(R.string.player_exit_ad_title),
                style = MaterialTheme.typography.headlineSmall,
                color = TeleQcPalette.OnSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                ControlButton(
                    label = stringResource(R.string.player_exit_ad_continue),
                    icon = null,
                    onClick = onContinue,
                    modifier = Modifier.focusRequester(keepWatching).testTag(PlayerTestTags.EXIT_CONTINUE),
                )
                ControlButton(
                    label = stringResource(R.string.player_exit_ad_confirm),
                    icon = null,
                    onClick = onQuit,
                    modifier = Modifier.testTag(PlayerTestTags.EXIT_CONFIRM),
                )
            }
        }
    }
    LaunchedEffect(Unit) { keepWatching.requestFocus() }
}
