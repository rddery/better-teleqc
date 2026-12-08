package ca.betterteleqc.tv.feature.player

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable

fun NavGraphBuilder.playerScreen(onBack: () -> Unit) {
    composable<PlayerRoute> { PlayerScreen(onBack = onBack) }
}

fun NavGraphBuilder.playbackLabScreen(onPlay: (PlayerRoute) -> Unit) {
    composable<PlaybackLabRoute> { PlaybackLabScreen(onPlay = onPlay) }
}
