package ca.betterteleqc.tv.core.testing

import ca.betterteleqc.tv.core.data.personal.FavoritesRepository
import ca.betterteleqc.tv.core.data.personal.PlaybackPreferencesRepository
import ca.betterteleqc.tv.core.data.personal.ProgressRepository
import ca.betterteleqc.tv.core.model.Favorite
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.PlaybackProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [ProgressRepository]; [items] is most recent first. Continue-watching rules are not applied. */
class FakeProgressRepository : ProgressRepository {
    val items = MutableStateFlow<List<PlaybackProgress>>(emptyList())

    override fun observe(videoId: String): Flow<PlaybackProgress?> =
        items.map { list -> list.firstOrNull { it.video.videoId == videoId } }

    override fun continueWatching(limit: Int): Flow<List<PlaybackProgress>> = items.map { it.take(limit) }

    override fun forProduct(productSlug: String): Flow<List<PlaybackProgress>> =
        items.map { list -> list.filter { it.productSlug == productSlug } }

    override suspend fun save(progress: PlaybackProgress) {
        items.value = listOf(progress) + items.value.filterNot { it.video == progress.video }
    }

    override suspend fun remove(videoId: String) {
        items.value = items.value.filterNot { it.video.videoId == videoId }
    }

    override suspend fun clear() {
        items.value = emptyList()
    }
}

/** In-memory [FavoritesRepository]; [items] is most recently added first. */
class FakeFavoritesRepository : FavoritesRepository {
    val items = MutableStateFlow<List<Favorite>>(emptyList())

    override fun favorites(): Flow<List<Favorite>> = items

    override fun isFavorite(productSlug: String): Flow<Boolean> =
        items.map { list -> list.any { it.productSlug == productSlug } }

    override suspend fun add(favorite: Favorite) {
        items.value = listOf(favorite) + items.value.filterNot { it.productSlug == favorite.productSlug }
    }

    override suspend fun remove(productSlug: String) {
        items.value = items.value.filterNot { it.productSlug == productSlug }
    }

    override suspend fun toggle(favorite: Favorite): Boolean {
        val present = items.value.any { it.productSlug == favorite.productSlug }
        if (present) remove(favorite.productSlug) else add(favorite)
        return !present
    }
}

class FakePlaybackPreferencesRepository(
    initial: PlaybackPreferences = PlaybackPreferences(),
) : PlaybackPreferencesRepository {
    val current = MutableStateFlow(initial)

    override val preferences: Flow<PlaybackPreferences> = current

    override suspend fun update(transform: (PlaybackPreferences) -> PlaybackPreferences) {
        current.value = transform(current.value)
    }
}
