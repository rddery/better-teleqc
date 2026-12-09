package ca.betterteleqc.tv.feature.player

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable

/**
 * The player. [onPlayNext] receives the next episode's route: navigate to it and drop the current player entry
 * from the back stack (`popUpTo<PlayerRoute> { inclusive = true }`).
 */
fun NavGraphBuilder.playerScreen(
    onBack: () -> Unit,
    onPlayNext: (PlayerRoute) -> Unit,
) {
    composable<PlayerRoute> { PlayerScreen(onBack = onBack, onPlayNext = onPlayNext) }
}

fun NavGraphBuilder.playbackLabScreen(onPlay: (PlayerRoute) -> Unit) {
    composable<PlaybackLabRoute> { PlaybackLabScreen(onPlay = onPlay) }
}
