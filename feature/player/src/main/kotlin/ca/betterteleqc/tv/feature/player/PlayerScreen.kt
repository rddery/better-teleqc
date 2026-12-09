package ca.betterteleqc.tv.feature.player

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.ui.PlayerView

/** Stateful entry point: wires the [PlayerViewModel] to [PlayerContent]. */
@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val player by viewModel.player.collectAsStateWithLifecycle()
    LifecycleStartEffect(Unit) {
        viewModel.onStart()
        onStopOrDispose { viewModel.onStop() }
    }
    PlayerContent(
        state = state,
        onAction = { action -> if (action == PlayerAction.Retry) viewModel.retry() },
        onBack = onBack,
        modifier = modifier,
        video = { player?.let { VideoPlayer(it) } },
    )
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
