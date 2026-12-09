package ca.betterteleqc.tv.core.data.personal

import ca.betterteleqc.tv.core.model.Favorite
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.PlaybackProgress
import kotlinx.coroutines.flow.Flow

/** Watch progress kept on the device (the app has no login). Keyed by Brightcove video id. */
interface ProgressRepository {
    fun observe(videoId: String): Flow<PlaybackProgress?>

    /**
     * "Continuer à regarder": unfinished videos, most recent first, at most one per show (its latest episode),
     * films and clips without a show each on their own.
     */
    fun continueWatching(limit: Int = DEFAULT_LIMIT): Flow<List<PlaybackProgress>>

    /**
     * Every saved position of one show (progress bars on its episodes, the Resume button), most recently
     * updated first, finished ones included.
     */
    fun forProduct(productSlug: String): Flow<List<PlaybackProgress>>

    suspend fun save(progress: PlaybackProgress)

    suspend fun remove(videoId: String)

    suspend fun clear()

    companion object {
        const val DEFAULT_LIMIT = 20
    }
}

/** "Mes favoris", kept on the device. Keyed by product slug. */
interface FavoritesRepository {
    /** Most recently added first. */
    fun favorites(): Flow<List<Favorite>>

    fun isFavorite(productSlug: String): Flow<Boolean>

    suspend fun add(favorite: Favorite)

    suspend fun remove(productSlug: String)

    /** Adds or removes; returns true if it is a favorite afterwards. */
    suspend fun toggle(favorite: Favorite): Boolean
}

/** Playback defaults ([PlaybackPreferences]) kept on the device. */
interface PlaybackPreferencesRepository {
    val preferences: Flow<PlaybackPreferences>

    suspend fun update(transform: (PlaybackPreferences) -> PlaybackPreferences)
}
