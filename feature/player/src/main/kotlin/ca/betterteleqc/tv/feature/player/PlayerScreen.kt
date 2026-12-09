package ca.betterteleqc.tv.feature.player

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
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

/**
 * Stateful entry point: wires the [PlayerViewModel] to [PlayerContent]. [onBack] leaves the player (Back, or the
 * end of playback with no next episode); [onPlayNext] replaces it with the next episode.
 */
@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    onPlayNext: (PlayerRoute) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val player by viewModel.player.collectAsStateWithLifecycle()
    val currentOnBack by rememberUpdatedState(onBack)
    val currentOnPlayNext by rememberUpdatedState(onPlayNext)
    LifecycleStartEffect(Unit) {
        viewModel.onStart()
        onStopOrDispose { viewModel.onStop() }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                PlayerEvent.Close -> currentOnBack()
                is PlayerEvent.PlayNext -> currentOnPlayNext(event.route)
            }
        }
    }
    PlayerContent(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        modifier = modifier,
        video = { player?.let { VideoSurface(it, keepScreenOn = state.playback.isPlaying) } },
    )
}

/**
 * Media3's PlayerView as a bare surface: the Compose controls draw everything else (`useController = false`) and
 * keys go to them, so the view takes no focus. Captions follow the system caption style. A MediaSession exposes
 * the player to Fire OS (Alexa voice transport, media keys when unfocused).
 */
@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(
    player: Player,
    keepScreenOn: Boolean,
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
                useController = false
                isFocusable = false
                isFocusableInTouchMode = false
                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                subtitleView?.apply {
                    setUserDefaultStyle()
                    setUserDefaultTextSize()
                }
            }
        },
        update = { view ->
            view.player = player
            view.keepScreenOn = keepScreenOn
        },
        onRelease = { view -> view.player = null },
    )
}
