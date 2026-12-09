package ca.betterteleqc.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import ca.betterteleqc.tv.core.designsystem.TeleQcPalette
import ca.betterteleqc.tv.feature.browse.browseScreen
import ca.betterteleqc.tv.feature.browse.productSetScreen
import ca.betterteleqc.tv.feature.browse.showcaseScreen
import ca.betterteleqc.tv.feature.details.detailsScreen
import ca.betterteleqc.tv.feature.home.HomeRoute
import ca.betterteleqc.tv.feature.home.homeScreen
import ca.betterteleqc.tv.feature.live.liveScreen
import ca.betterteleqc.tv.feature.player.PlaybackLabRoute
import ca.betterteleqc.tv.feature.player.PlayerRoute
import ca.betterteleqc.tv.feature.player.playbackLabScreen
import ca.betterteleqc.tv.feature.player.playerScreen
import ca.betterteleqc.tv.feature.search.searchScreen
import ca.betterteleqc.tv.feature.settings.settingsScreen

/**
 * The app: a top navigation bar over the top-level screens (hidden on details, grids and the player), and one
 * navigation graph. Back on a top-level screen goes to the bar, then to Home, then leaves the app.
 */
@Composable
fun TeleQcApp(
    appVersion: String,
    debugTools: Boolean,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val tab = TopLevelTab.of(entry, navController.previousBackStackEntry)
    val currentTabFocus = remember { FocusRequester() }
    var barHasFocus by remember { mutableStateOf(false) }

    // Screens draw on the page background: heroes and backdrops fade into exactly this colour.
    Surface(
        modifier = modifier.fillMaxSize(),
        colors = SurfaceDefaults.colors(containerColor = TeleQcPalette.Background),
    ) {
        Column(Modifier.fillMaxSize()) {
            if (tab != null) {
                TopNavigationBar(
                    current = tab,
                    onSelect = navController::openTab,
                    currentTabFocus = currentTabFocus,
                    onFocusChange = { barHasFocus = it },
                )
            }
            NavHost(navController = navController, startDestination = HomeRoute, modifier = Modifier.weight(1f)) {
                homeScreen(onOpen = navController::open)
                browseScreen(onOpen = navController::open)
                showcaseScreen(onOpen = navController::open)
                productSetScreen(onOpen = navController::open)
                detailsScreen(onOpen = navController::open)
                liveScreen(onWatch = navController::watch, onOpen = navController::open)
                searchScreen(onOpen = navController::open)
                settingsScreen(
                    appVersion = appVersion,
                    onOpenPlaybackLab = if (debugTools) ({ navController.navigate(PlaybackLabRoute) }) else null,
                )
                playerScreen(
                    onBack = { navController.popBackStack() },
                    onPlayNext = { route ->
                        navController.navigate(route) { popUpTo<PlayerRoute> { inclusive = true } }
                    },
                )
                if (debugTools) playbackLabScreen(onPlay = { navController.navigate(it) })
            }
        }
    }
    // Declared after the NavHost so it takes precedence over the NavHost's own "pop" on top-level screens
    // (the last registered back callback wins); screens opened over a tab keep the normal pop.
    BackHandler(enabled = tab != null && !(tab == TopLevelTab.Home && barHasFocus)) {
        if (!barHasFocus) currentTabFocus.requestFocus() else navController.openTab(TopLevelTab.Home)
    }
}
