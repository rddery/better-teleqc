package ca.betterteleqc.tv

import androidx.annotation.StringRes
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import ca.betterteleqc.tv.feature.browse.BrowseRoute
import ca.betterteleqc.tv.feature.browse.ShowcaseRoute
import ca.betterteleqc.tv.feature.home.HomeRoute
import ca.betterteleqc.tv.feature.live.LiveRoute
import ca.betterteleqc.tv.feature.search.SearchRoute
import ca.betterteleqc.tv.feature.settings.SettingsRoute

/** The top navigation bar's destinations, in order. "Jeunesse" is the `jeunesse` section page. */
internal enum class TopLevelTab(
    @param:StringRes val label: Int,
    val route: Any,
) {
    Home(R.string.nav_home, HomeRoute),
    Browse(R.string.nav_browse, BrowseRoute),
    Live(R.string.nav_live, LiveRoute),
    Jeunesse(R.string.nav_jeunesse, ShowcaseRoute(JEUNESSE_SLUG)),
    Search(R.string.nav_search, SearchRoute),
    Settings(R.string.nav_settings, SettingsRoute),
    ;

    fun matches(entry: NavBackStackEntry): Boolean {
        val destination = entry.destination
        return when (this) {
            Home -> destination.hasRoute<HomeRoute>()
            Browse -> destination.hasRoute<BrowseRoute>()
            Live -> destination.hasRoute<LiveRoute>()
            Jeunesse -> destination.hasRoute<ShowcaseRoute>() && entry.toRoute<ShowcaseRoute>().slug == JEUNESSE_SLUG
            Search -> destination.hasRoute<SearchRoute>()
            Settings -> destination.hasRoute<SettingsRoute>()
        }
    }

    companion object {
        /**
         * The tab [entry] belongs to when it is a top-level screen: Home itself, or a tab screen opened over
         * Home. A section or grid opened from a card is not top-level, even if it is the same page.
         */
        fun of(
            entry: NavBackStackEntry?,
            previous: NavBackStackEntry?,
        ): TopLevelTab? =
            entry
                ?.let { current -> entries.firstOrNull { it.matches(current) } }
                ?.takeIf { it == Home || (previous != null && Home.matches(previous)) }
    }
}

internal const val JEUNESSE_SLUG = "jeunesse"
