package ca.betterteleqc.tv

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import ca.betterteleqc.tv.core.model.CardItem
import ca.betterteleqc.tv.feature.home.HomePlaceholderItems
import ca.betterteleqc.tv.feature.home.HomeScreen
import ca.betterteleqc.tv.feature.player.PlaybackLabEntries
import ca.betterteleqc.tv.feature.player.PlaybackLabRoute
import ca.betterteleqc.tv.feature.player.playbackLabScreen
import ca.betterteleqc.tv.feature.player.playerScreen

private const val LAB_ID = "labo"
private const val LIVE_ID = "en-direct"

/** Phase 2 home: placeholder rails, "En direct" plays the live channel; debug builds add the playback lab. */
internal val HomeItems: List<CardItem> =
    if (BuildConfig.DEBUG) listOf(CardItem(LAB_ID, "Labo de lecture")) + HomePlaceholderItems else HomePlaceholderItems

@Composable
fun TeleQcNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = HomeRoute) {
        composable<HomeRoute> {
            HomeScreen(
                items = HomeItems,
                onItemClick = { item ->
                    when (item.id) {
                        LAB_ID -> navController.navigate(PlaybackLabRoute)
                        LIVE_ID -> navController.navigate(PlaybackLabEntries.first().route)
                    }
                },
            )
        }
        if (BuildConfig.DEBUG) playbackLabScreen(onPlay = { navController.navigate(it) })
        playerScreen(onBack = { navController.popBackStack() })
    }
}
