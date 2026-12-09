package ca.betterteleqc.tv.feature.live

import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.LiveChannel
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.testing.FakeLiveRepository
import ca.betterteleqc.tv.core.testing.MainDispatcherRule
import ca.betterteleqc.tv.core.testing.SampleData
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val live = FakeLiveRepository()

    private fun TestScope.viewModel(): LiveViewModel {
        val viewModel = LiveViewModel(live)
        backgroundScope.launch { viewModel.state.collect() }
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun everyChannelStartsLoading() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            assertThat(viewModel.state.value.keys).containsExactlyElementsIn(LiveChannel.entries)
            assertThat(viewModel.state.value.values).containsExactly(LoadState.Loading, LoadState.Loading)
        }

    @Test
    fun channelsLoadIndependently() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            val schedule = SampleData.liveSchedule(LiveChannel.TeleQuebec)
            live.scheduleState(LiveChannel.TeleQuebec).value = LoadState.Ready(schedule)
            live.scheduleState(LiveChannel.Jeunesse).value = LoadState.Failed(DataError.Network)
            advanceUntilIdle()

            assertThat(viewModel.state.value[LiveChannel.TeleQuebec]).isEqualTo(LoadState.Ready(schedule))
            assertThat(viewModel.state.value[LiveChannel.Jeunesse]).isEqualTo(LoadState.Failed(DataError.Network))
        }

    @Test
    fun retryReloadsOnlyThatChannel() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            live.scheduleState(LiveChannel.Jeunesse).value = LoadState.Failed(DataError.Network)
            advanceUntilIdle()

            viewModel.retry(LiveChannel.Jeunesse)
            advanceUntilIdle()

            assertThat(live.refreshes).containsExactly(LiveChannel.Jeunesse)
        }
}
