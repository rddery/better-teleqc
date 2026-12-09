package ca.betterteleqc.tv.core.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import ca.betterteleqc.tv.core.data.personal.PlaybackPreferencesRepository
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject

/**
 * [PlaybackPreferencesRepository] on a Preferences DataStore. Missing keys and unknown enum names read as the
 * defaults of [PlaybackPreferences]; an unreadable file reads as all defaults; [update] is one atomic edit.
 */
class DataStorePlaybackPreferencesRepository
    @Inject
    constructor(
        private val dataStore: DataStore<Preferences>,
    ) : PlaybackPreferencesRepository {
        override val preferences: Flow<PlaybackPreferences> =
            dataStore.data
                .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
                .map { it.toPlaybackPreferences() }
                .distinctUntilChanged()

        override suspend fun update(transform: (PlaybackPreferences) -> PlaybackPreferences) {
            dataStore.edit { stored -> stored.write(transform(stored.toPlaybackPreferences())) }
        }

        private fun Preferences.toPlaybackPreferences(): PlaybackPreferences {
            val defaults = PlaybackPreferences()
            return PlaybackPreferences(
                subtitlesEnabled = this[SUBTITLES_ENABLED] ?: defaults.subtitlesEnabled,
                language = this[LANGUAGE] ?: defaults.language,
                describedVideo = this[DESCRIBED_VIDEO] ?: defaults.describedVideo,
                quality = QualityCap.entries.firstOrNull { it.name == this[QUALITY] } ?: defaults.quality,
                autoplayNext = this[AUTOPLAY_NEXT] ?: defaults.autoplayNext,
            )
        }

        private fun MutablePreferences.write(value: PlaybackPreferences) {
            this[SUBTITLES_ENABLED] = value.subtitlesEnabled
            this[LANGUAGE] = value.language
            this[DESCRIBED_VIDEO] = value.describedVideo
            this[QUALITY] = value.quality.name
            this[AUTOPLAY_NEXT] = value.autoplayNext
        }

        internal companion object {
            val SUBTITLES_ENABLED = booleanPreferencesKey("subtitles_enabled")
            val LANGUAGE = stringPreferencesKey("language")
            val DESCRIBED_VIDEO = booleanPreferencesKey("described_video")
            val QUALITY = stringPreferencesKey("quality")
            val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        }
    }
