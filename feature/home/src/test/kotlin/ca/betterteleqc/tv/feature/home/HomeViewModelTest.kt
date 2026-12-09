package ca.betterteleqc.tv.feature.home

import app.cash.turbine.test
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.HomeContent
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.testing.FakeCatalogRepository
import ca.betterteleqc.tv.core.testing.MainDispatcherRule
import ca.betterteleqc.tv.core.testing.SampleData
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule
    val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val catalog = FakeCatalogRepository()
    private val viewModel by lazy { HomeViewModel(catalog) }

    @Test
    fun startsLoadingThenShowsTheCatalogHome() =
        runTest {
            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(LoadState.Loading)
                val home = SampleData.home()
                catalog.homeState.value = LoadState.Ready(home)
                assertThat(awaitItem()).isEqualTo(LoadState.Ready(home))
            }
        }

    @Test
    fun failureIsExposedAndRetryForcesARefresh() =
        runTest {
            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(LoadState.Loading)
                catalog.homeState.value = LoadState.Failed(DataError.Network)
                assertThat(awaitItem()).isEqualTo(LoadState.Failed(DataError.Network))
                assertThat(catalog.refreshes).isEmpty()

                viewModel.retry()
                testScheduler.runCurrent()
                assertThat(catalog.refreshes).containsExactly("home")
                catalog.homeState.value = LoadState.Ready(HomeContent(emptyList(), emptyList()))

                assertThat(awaitItem()).isInstanceOf(LoadState.Ready::class.java)
            }
        }
}
