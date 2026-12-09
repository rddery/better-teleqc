package ca.betterteleqc.tv.feature.player

import ca.betterteleqc.tv.core.data.catalog.CatalogRepository
import ca.betterteleqc.tv.core.model.DataException
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.Playable
import ca.betterteleqc.tv.core.model.Tile
import ca.betterteleqc.tv.core.model.toPlayable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Finds the episode to chain after [PlayerRoute]: the play-next feed when the route has one, else the next
 * episode number of the season, else the first episode of the next season. Null when there is none.
 */
internal class NextEpisodeFinder(
    private val catalog: CatalogRepository,
) {
    suspend fun find(route: PlayerRoute): Playable? =
        try {
            fromFeed(route) ?: fromEpisodeNumbers(route)
        } catch (
            @Suppress("SwallowedException") e: DataException,
        ) {
            null
        }

    private suspend fun fromFeed(route: PlayerRoute): Playable? =
        route.playNextFeedUrl?.let { catalog.playNext(it)?.toPlayable() }

    private suspend fun fromEpisodeNumbers(route: PlayerRoute): Playable? {
        val slug = route.productSlug
        val season = route.seasonNumber
        val episode = route.episodeNumber
        if (slug == null || season == null || episode == null) return null
        return nextInSeason(slug, season, episode) ?: firstOfNextSeason(slug, season)
    }

    private suspend fun nextInSeason(
        slug: String,
        season: Int,
        episode: Int,
    ): Playable? =
        settled(catalog.episodes(slug, season))?.firstOrNull { it.episodeNumber == episode + 1 }?.toPlayable()

    private suspend fun firstOfNextSeason(
        slug: String,
        season: Int,
    ): Playable? {
        val seasons = settled(catalog.product(slug))?.seasons.orEmpty()
        val nextSeason = seasons.map { it.number }.filter { it > season }.minOrNull()
        val tiles = nextSeason?.let { settled(catalog.episodes(slug, it)) }.orEmpty()
        return tiles.filter { it.toPlayable() != null }.minByOrNull(Tile::episodeSortKey)?.toPlayable()
    }

    /** The first value that is not [LoadState.Loading]; null when it failed. */
    private suspend fun <T> settled(flow: Flow<LoadState<T>>): T? =
        (flow.first { it !is LoadState.Loading } as? LoadState.Ready)?.value
}

private fun Tile.episodeSortKey(): Int = episodeNumber ?: Int.MAX_VALUE
