package ca.betterteleqc.tv.feature.settings

import ca.betterteleqc.tv.core.model.Favorite
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.PlaybackProgress
import ca.betterteleqc.tv.core.model.QualityCap
import ca.betterteleqc.tv.core.model.TileKind
import ca.betterteleqc.tv.core.model.VideoRef
import ca.betterteleqc.tv.core.testing.FakeFavoritesRepository
import ca.betterteleqc.tv.core.testing.FakePlaybackPreferencesRepository
import ca.betterteleqc.tv.core.testing.FakeProgressRepository
import ca.betterteleqc.tv.core.testing.MainDispatcherRule
import ca.betterteleqc.tv.core.testing.SampleData
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val progress = FakeProgressRepository()
    private val favorites = FakeFavoritesRepository()
    private val preferences = FakePlaybackPreferencesRepository()

    // Lazy: viewModelScope must be created after MainDispatcherRule has installed the test dispatcher.
    private val viewModel by lazy { SettingsViewModel(progress, favorites, preferences) }

    private fun seed() {
        progress.items.value =
            listOf(
                PlaybackProgress(VideoRef("1"), "Épisode 1", 5.minutes, 44.minutes, SampleData.Now),
                PlaybackProgress(VideoRef("2"), "Épisode 2", 9.minutes, 44.minutes, SampleData.Now),
            )
        favorites.items.value =
            listOf("epique", "belle-et-bum").map { Favorite(it, it, TileKind.Series, SampleData.Now) }
    }

    @Test
    fun firstPressOnlyAsksForConfirmation() =
        runTest(main.dispatcher) {
            seed()
            viewModel.onClear(ClearAction.History)
            advanceUntilIdle()

            assertThat(viewModel.state.value).isEqualTo(SettingsUiState(pending = ClearAction.History))
            assertThat(progress.items.value).hasSize(2)
        }

    @Test
    fun secondPressClearsTheHistory() =
        runTest(main.dispatcher) {
            seed()
            viewModel.onClear(ClearAction.History)
            viewModel.onClear(ClearAction.History)
            advanceUntilIdle()

            assertThat(progress.items.value).isEmpty()
            assertThat(favorites.items.value).hasSize(2)
            assertThat(viewModel.state.value).isEqualTo(SettingsUiState(done = ClearAction.History))
        }

    @Test
    fun secondPressRemovesEveryFavorite() =
        runTest(main.dispatcher) {
            seed()
            viewModel.onClear(ClearAction.Favorites)
            viewModel.onClear(ClearAction.Favorites)
            advanceUntilIdle()

            assertThat(favorites.items.value).isEmpty()
            assertThat(progress.items.value).hasSize(2)
            assertThat(viewModel.state.value.done).isEqualTo(ClearAction.Favorites)
        }

    @Test
    fun pressingAnotherActionRestartsTheConfirmation() =
        runTest(main.dispatcher) {
            seed()
            viewModel.onClear(ClearAction.History)
            viewModel.onClear(ClearAction.Favorites)
            advanceUntilIdle()

            assertThat(viewModel.state.value).isEqualTo(SettingsUiState(pending = ClearAction.Favorites))
            assertThat(progress.items.value).hasSize(2)
            assertThat(favorites.items.value).hasSize(2)
        }

    @Test
    fun resetCancelsThePendingConfirmation() =
        runTest(main.dispatcher) {
            seed()
            viewModel.onClear(ClearAction.History)
            viewModel.reset()
            viewModel.onClear(ClearAction.History)
            advanceUntilIdle()

            assertThat(progress.items.value).hasSize(2)
            assertThat(viewModel.state.value.pending).isEqualTo(ClearAction.History)
        }

    @Test
    fun stateExposesThePlaybackPreferences() =
        runTest(main.dispatcher) {
            assertThat(viewModel.state.value.preferences).isEqualTo(PlaybackPreferences())
            preferences.current.value = PlaybackPreferences(subtitlesEnabled = true, quality = QualityCap.Max480p)
            advanceUntilIdle()

            assertThat(viewModel.state.value.preferences)
                .isEqualTo(PlaybackPreferences(subtitlesEnabled = true, quality = QualityCap.Max480p))
        }

    @Test
    fun cyclingTogglesTheBooleanSettings() =
        runTest(main.dispatcher) {
            viewModel.onCyclePreference(SettingsItem.Subtitles)
            viewModel.onCyclePreference(SettingsItem.DescribedVideo)
            viewModel.onCyclePreference(SettingsItem.Autoplay)
            advanceUntilIdle()

            assertThat(preferences.current.value)
                .isEqualTo(PlaybackPreferences(subtitlesEnabled = true, describedVideo = true, autoplayNext = false))
            viewModel.onCyclePreference(SettingsItem.Subtitles)
            advanceUntilIdle()
            assertThat(viewModel.state.value.preferences.subtitlesEnabled).isFalse()
        }

    @Test
    fun cyclingQualityGoesAroundTheCaps() =
        runTest(main.dispatcher) {
            val seen = mutableListOf<QualityCap>()
            repeat(3) {
                viewModel.onCyclePreference(SettingsItem.Quality)
                advanceUntilIdle()
                seen += preferences.current.value.quality
            }
            assertThat(seen).containsExactly(QualityCap.Max720p, QualityCap.Max480p, QualityCap.Auto).inOrder()
        }

    @Test
    fun cyclingAnInformationEntryChangesNothing() =
        runTest(main.dispatcher) {
            viewModel.onCyclePreference(SettingsItem.About)
            advanceUntilIdle()
            assertThat(preferences.current.value).isEqualTo(PlaybackPreferences())
        }

    @Test
    fun clearStateAndPreferencesAreIndependent() =
        runTest(main.dispatcher) {
            viewModel.onCyclePreference(SettingsItem.Subtitles)
            viewModel.onClear(ClearAction.History)
            advanceUntilIdle()
            viewModel.reset()
            advanceUntilIdle()

            assertThat(viewModel.state.value)
                .isEqualTo(SettingsUiState(preferences = PlaybackPreferences(subtitlesEnabled = true)))
        }
}
