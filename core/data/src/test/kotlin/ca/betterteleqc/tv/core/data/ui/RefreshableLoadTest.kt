package ca.betterteleqc.tv.core.data.ui

import app.cash.turbine.test
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.LoadState
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class RefreshableLoadTest {
    @Test
    fun `passes the repository states through and forces a refresh on retry`() =
        runTest {
            val calls = mutableListOf<Boolean>()
            val upstream = MutableStateFlow<LoadState<String>>(LoadState.Loading)
            val load =
                RefreshableLoad(backgroundScope) { force ->
                    calls += force
                    upstream
                }

            load.state.test {
                assertThat(awaitItem()).isEqualTo(LoadState.Loading)
                upstream.value = LoadState.Failed(DataError.Network)
                assertThat(awaitItem()).isEqualTo(LoadState.Failed(DataError.Network))

                load.refresh()
                // The retry's Loading is swallowed: the error stays until the new answer.
                upstream.value = LoadState.Ready("contenu")
                assertThat(awaitItem()).isEqualTo(LoadState.Ready("contenu"))
                assertThat(calls).containsExactly(false, true).inOrder()
            }
        }

    @Test
    fun `content stays on screen while a new load starts`() =
        runTest {
            var answer: LoadState<String> = LoadState.Ready("ancien")
            val load = RefreshableLoad(backgroundScope) { flowOf(LoadState.Loading, answer) }

            load.state.test {
                assertThat(awaitItem()).isEqualTo(LoadState.Loading)
                assertThat(awaitItem()).isEqualTo(LoadState.Ready("ancien"))

                answer = LoadState.Ready("nouveau")
                load.refresh()
                assertThat(awaitItem()).isEqualTo(LoadState.Ready("ancien", isRefreshing = true))
                assertThat(awaitItem()).isEqualTo(LoadState.Ready("nouveau"))
            }
        }
}
