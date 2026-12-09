package ca.betterteleqc.tv.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.TvSafeArea

/**
 * Stateless player screen: draws [state] over [video] (the surface, supplied by the caller so tests need no
 * ExoPlayer) and reports what the viewer asks for through [onAction]. [onBack] leaves the player.
 */
@Composable
fun PlayerContent(
    state: PlayerUiState,
    onAction: (PlayerAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    video: @Composable () -> Unit = {},
) {
    Box(modifier.fillMaxSize().background(Color.Black)) {
        when (val phase = state.phase) {
            PlayerPhase.Loading -> Message(stringResource(R.string.player_loading))
            PlayerPhase.Ready -> video()
            is PlayerPhase.Failed ->
                PlayerError(phase.failure, onRetry = { onAction(PlayerAction.Retry) }, onBack = onBack)
        }
    }
}

@Composable
internal fun PlayerError(
    failure: PlayerFailure,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val retry = remember { FocusRequester() }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(horizontal = TvSafeArea.horizontal, vertical = TvSafeArea.vertical),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = failure.message(),
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 720.dp).testTag(PlayerTestTags.ERROR),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(onClick = onRetry, modifier = Modifier.focusRequester(retry)) {
                Text(stringResource(R.string.player_retry))
            }
            Button(onClick = onBack) { Text(stringResource(R.string.player_back)) }
        }
    }
    LaunchedEffect(failure) { retry.requestFocus() }
}

@Composable
private fun Message(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = Color.White)
    }
}

@Composable
@ReadOnlyComposable
internal fun PlayerFailure.message(): String =
    when (this) {
        PlayerFailure.GeoBlocked -> stringResource(R.string.player_error_geo)
        PlayerFailure.NotFound -> stringResource(R.string.player_error_not_found)
        PlayerFailure.NotAvailable -> stringResource(R.string.player_error_not_available)
        PlayerFailure.NoPlayableSource -> stringResource(R.string.player_error_no_source)
        PlayerFailure.Network -> stringResource(R.string.player_error_network)
        PlayerFailure.Drm -> stringResource(R.string.player_error_drm)
        is PlayerFailure.Other -> stringResource(R.string.player_error_other, code)
    }

object PlayerTestTags {
    const val VIDEO = "player_video"
    const val ERROR = "player_error"
}
