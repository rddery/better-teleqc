package ca.betterteleqc.tv.core.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class DataStorePlaybackPreferencesRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun file(): File = File(folder.root, "playback_preferences.preferences_pb")

    private fun TestScope.dataStore(file: File = file()): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))) { file }

    @Test
    fun emptyStoreReadsAsDefaults() =
        runTest {
            val repository = DataStorePlaybackPreferencesRepository(dataStore())
            assertThat(repository.preferences.first()).isEqualTo(PlaybackPreferences())
        }

    @Test
    fun everyFieldRoundTrips() =
        runTest {
            val repository = DataStorePlaybackPreferencesRepository(dataStore())
            val changed =
                PlaybackPreferences(
                    subtitlesEnabled = true,
                    language = "en",
                    describedVideo = true,
                    quality = QualityCap.Max480p,
                    autoplayNext = false,
                )
            repository.update { changed }
            assertThat(repository.preferences.first()).isEqualTo(changed)
        }

    @Test
    fun partialUpdateKeepsTheOtherFields() =
        runTest {
            val repository = DataStorePlaybackPreferencesRepository(dataStore())
            repository.update { it.copy(subtitlesEnabled = true, quality = QualityCap.Max720p) }
            repository.update { it.copy(autoplayNext = false) }

            assertThat(repository.preferences.first())
                .isEqualTo(
                    PlaybackPreferences(subtitlesEnabled = true, quality = QualityCap.Max720p, autoplayNext = false),
                )
        }

    @Test
    fun unknownQualityNameFallsBackToTheDefault() =
        runTest {
            val store = dataStore()
            store.edit { it[stringPreferencesKey("quality")] = "Max4K" }
            val repository = DataStorePlaybackPreferencesRepository(store)

            assertThat(repository.preferences.first()).isEqualTo(PlaybackPreferences())
            repository.update { it.copy(subtitlesEnabled = true) }
            assertThat(repository.preferences.first())
                .isEqualTo(PlaybackPreferences(subtitlesEnabled = true, quality = QualityCap.Auto))
        }

    @Test
    fun corruptedFileReadsAsDefaults() =
        runTest {
            val file = file()
            file.writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6, 7))
            val repository = DataStorePlaybackPreferencesRepository(dataStore(file))

            assertThat(repository.preferences.first()).isEqualTo(PlaybackPreferences())
        }

    @Test
    fun ioErrorsReadAsDefaults() =
        runTest {
            val failing =
                object : DataStore<Preferences> {
                    override val data: Flow<Preferences> = flow { throw IOException("disk") }

                    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                        throw IOException("disk")
                }
            val repository = DataStorePlaybackPreferencesRepository(failing)

            assertThat(repository.preferences.first()).isEqualTo(PlaybackPreferences())
        }
}
