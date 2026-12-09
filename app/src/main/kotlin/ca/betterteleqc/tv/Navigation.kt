package ca.betterteleqc.tv

import androidx.navigation.NavController
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.LiveSchedule
import ca.betterteleqc.tv.feature.browse.ProductSetRoute
import ca.betterteleqc.tv.feature.browse.ShowcaseRoute
import ca.betterteleqc.tv.feature.details.DetailsRoute
import ca.betterteleqc.tv.feature.home.HomeRoute
import ca.betterteleqc.tv.feature.player.PlayerRoute

/** Where every card, button and "Voir tout" in the app leads. */
internal fun NavController.open(destination: Destination) {
    val route: Any =
        when (destination) {
            is Destination.Product -> DetailsRoute(destination.slug)
            is Destination.Play -> PlayerRoute(destination.video.videoId, adConfigId = destination.video.adConfigId)
            is Destination.ProductSet -> ProductSetRoute(destination.slug)
            is Destination.Showcase -> ShowcaseRoute(destination.slug)
        }
    navigate(route)
}

/** Live channels never send an ad configuration (the Playback API answers 502 with one). */
internal fun NavController.watch(schedule: LiveSchedule) {
    navigate(PlayerRoute(schedule.video.videoId, title = schedule.channel.displayName, isLive = true))
}

/**
 * Switches tab: one copy of each tab screen over Home, each keeping its own state (scroll, focus, search query)
 * when you come back to it.
 */
internal fun NavController.openTab(tab: TopLevelTab) {
    navigate(tab.route) {
        popUpTo<HomeRoute> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
