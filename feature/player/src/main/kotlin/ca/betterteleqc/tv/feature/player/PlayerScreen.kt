package ca.betterteleqc.tv.feature.player

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.TvSafeArea

/** Stateful entry point: wires the [PlayerViewModel] to [PlayerContent]. */
@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val player by viewModel.player.collectAsStateWithLifecycle()
    PlayerContent(
        state = state,
        player = player,
        onStart = viewModel::onStart,
        onStop = viewModel::onStop,
        onRetry = viewModel::retry,
        onBack = onBack,
        modifier = modifier,
    )
}

/** Stateless player screen. [onStart]/[onStop] follow the screen's lifecycle (the player is released on stop). */
@Composable
fun PlayerContent(
    state: PlayerUiState,
    player: Player?,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnStart by rememberUpdatedState(onStart)
    val currentOnStop by rememberUpdatedState(onStop)
    LifecycleStartEffect(Unit) {
        currentOnStart()
        onStopOrDispose { currentOnStop() }
    }
    Box(modifier.fillMaxSize().background(Color.Black)) {
        when (state) {
            PlayerUiState.Loading -> Message(stringResource(R.string.player_loading))
            PlayerUiState.Playing -> player?.let { VideoPlayer(it) }
            is PlayerUiState.Failed -> PlayerError(state.failure, onRetry = onRetry, onBack = onBack)
        }
    }
}

/**
 * Media3's PlayerView: its controller already handles the D-pad and the remote's media keys while focused.
 * A MediaSession exposes the player to Fire OS (Alexa voice transport, media keys when unfocused).
 */
@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayer(
    player: Player,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    DisposableEffect(player) {
        val session = MediaSession.Builder(context, player).setId("player-${System.identityHashCode(player)}").build()
        onDispose { session.release() }
    }
    AndroidView(
        modifier = modifier.fillMaxSize().testTag(PlayerTestTags.VIDEO),
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                useController = true
                keepScreenOn = true
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                isFocusable = true
                isFocusableInTouchMode = true
            }
        },
        update = { view ->
            view.player = player
            view.requestFocus()
        },
        onRelease = { view -> view.player = null },
    )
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
        PlayerFailure.NoPlayableSource -> stringResource(R.string.player_error_no_source)
        PlayerFailure.Network -> stringResource(R.string.player_error_network)
        PlayerFailure.Drm -> stringResource(R.string.player_error_drm)
        is PlayerFailure.Other -> stringResource(R.string.player_error_other, code)
    }

object PlayerTestTags {
    const val VIDEO = "player_video"
    const val ERROR = "player_error"
}
