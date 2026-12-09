package ca.betterteleqc.tv.core.data.catalog

import app.cash.turbine.test
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterException
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class StaleWhileRevalidateTest {
    private val policies = mutableListOf<ReadPolicy>()

    private fun loader(vararg results: Any) =
        swr@{ policy: ReadPolicy ->
            policies += policy
            when (val next = results[policies.size - 1]) {
                is DataError -> throw ApplicasterException(next)
                else -> next as Loaded<*>
            }
        }

    @Test
    fun `fresh cache emits once`() =
        runTest {
            val load = loader(Loaded("a", isStale = false))
            staleWhileRevalidate(forceRefresh = false) { load(it) }.test {
                assertThat(awaitItem()).isEqualTo(LoadState.Loading)
                assertThat(awaitItem()).isEqualTo(LoadState.Ready("a"))
                awaitComplete()
            }
            assertThat(policies).containsExactly(ReadPolicy.CacheFirst)
        }

    @Test
    fun `stale cache shows at once, then the refreshed value`() =
        runTest {
            val load = loader(Loaded("old", isStale = true), Loaded("new", isStale = false))
            staleWhileRevalidate(forceRefresh = false) { load(it) }.test {
                assertThat(awaitItem()).isEqualTo(LoadState.Loading)
                assertThat(awaitItem()).isEqualTo(LoadState.Ready("old", isRefreshing = true))
                assertThat(awaitItem()).isEqualTo(LoadState.Ready("new"))
                awaitComplete()
            }
            assertThat(policies).containsExactly(ReadPolicy.CacheFirst, ReadPolicy.Fresh).inOrder()
        }

    @Test
    fun `refresh that throws keeps the stale value with the error`() =
        runTest {
            val load = loader(Loaded("old", isStale = true), DataError.Network)
            staleWhileRevalidate(forceRefresh = false) { load(it) }.test {
                skipItems(2)
                assertThat(awaitItem()).isEqualTo(LoadState.Ready("old", refreshError = DataError.Network))
                awaitComplete()
            }
        }

    @Test
    fun `refresh that partly fails reports its error`() =
        runTest {
            val load =
                loader(Loaded("old", isStale = true), Loaded("mixed", isStale = true, error = DataError.Server(502)))
            staleWhileRevalidate(forceRefresh = false) { load(it) }.test {
                skipItems(2)
                assertThat(awaitItem()).isEqualTo(LoadState.Ready("mixed", refreshError = DataError.Server(502)))
                awaitComplete()
            }
        }

    @Test
    fun `nothing at all fails`() =
        runTest {
            val load = loader(DataError.NotFound)
            staleWhileRevalidate(forceRefresh = false) { load(it) }.test {
                assertThat(awaitItem()).isEqualTo(LoadState.Loading)
                assertThat(awaitItem()).isEqualTo(LoadState.Failed(DataError.NotFound))
                awaitComplete()
            }
        }

    @Test
    fun `forced refresh goes to the network once, even if it falls back to a stale copy`() =
        runTest {
            val load = loader(Loaded("cached", isStale = true, error = DataError.Network))
            staleWhileRevalidate(forceRefresh = true) { load(it) }.test {
                assertThat(awaitItem()).isEqualTo(LoadState.Loading)
                assertThat(awaitItem()).isEqualTo(LoadState.Ready("cached", refreshError = DataError.Network))
                awaitComplete()
            }
            assertThat(policies).containsExactly(ReadPolicy.Network)
        }

    @Test
    fun `map transforms ready values only`() {
        assertThat(
            LoadState.Ready(2, isRefreshing = true).map { it * 2 },
        ).isEqualTo(LoadState.Ready(4, isRefreshing = true))
        assertThat(LoadState.Loading.map { value: Int -> value * 2 }).isEqualTo(LoadState.Loading)
        assertThat(
            LoadState.Failed(DataError.Parse).map { value: Int -> value * 2 },
        ).isEqualTo(LoadState.Failed(DataError.Parse))
    }
}
