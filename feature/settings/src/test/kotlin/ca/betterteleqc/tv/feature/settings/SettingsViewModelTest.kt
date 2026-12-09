package ca.betterteleqc.tv.feature.settings

import ca.betterteleqc.tv.core.model.Favorite
import ca.betterteleqc.tv.core.model.PlaybackProgress
import ca.betterteleqc.tv.core.model.TileKind
import ca.betterteleqc.tv.core.model.VideoRef
import ca.betterteleqc.tv.core.testing.FakeFavoritesRepository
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
    private val viewModel = SettingsViewModel(progress, favorites)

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
}
