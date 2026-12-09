package ca.betterteleqc.tv.feature.search

import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.testing.FakeCatalogRepository
import ca.betterteleqc.tv.core.testing.MainDispatcherRule
import ca.betterteleqc.tv.core.testing.SampleData
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val catalog = FakeCatalogRepository()
    private val tiles = SampleData.tiles("telejournal", 3)

    private fun TestScope.viewModel(): SearchViewModel {
        val viewModel = SearchViewModel(catalog)
        backgroundScope.launch { viewModel.results.collect() }
        runCurrent()
        return viewModel
    }

    private fun TestScope.settle() {
        advanceTimeBy(SearchViewModel.DEBOUNCE_MS + 1)
        runCurrent()
    }

    @Test
    fun startsIdleWithAnEmptyQuery() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            settle()
            assertThat(viewModel.query.value).isEmpty()
            assertThat(viewModel.results.value).isEqualTo(SearchState.Idle)
            assertThat(catalog.searchQueries).isEmpty()
        }

    @Test
    fun nothingIsSearchedBelowTwoCharacters() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.onQueryChange("a")
            settle()
            viewModel.onQueryChange("   ")
            settle()
            viewModel.onQueryChange(" b ")
            settle()

            assertThat(viewModel.results.value).isEqualTo(SearchState.Idle)
            assertThat(catalog.searchQueries).isEmpty()
        }

    @Test
    fun debouncesKeystrokesAndSearchesOnlyTheLastQuery() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            catalog.searchResults["tele"] = tiles
            viewModel.onQueryChange("te")
            advanceTimeBy(100)
            viewModel.onQueryChange("tel")
            advanceTimeBy(100)
            viewModel.onQueryChange("tele")
            advanceTimeBy(SearchViewModel.DEBOUNCE_MS - 1)
            runCurrent()
            assertThat(catalog.searchQueries).isEmpty()

            advanceTimeBy(2)
            runCurrent()
            assertThat(catalog.searchQueries).containsExactly("tele")
            assertThat(viewModel.results.value).isEqualTo(SearchState.Results(tiles))
        }

    @Test
    fun theQueryIsTrimmedBeforeSearching() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            catalog.searchResults["tele"] = tiles
            viewModel.onQueryChange("  tele ")
            settle()

            assertThat(catalog.searchQueries).containsExactly("tele")
            assertThat(viewModel.query.value).isEqualTo("  tele ")
        }

    @Test
    fun noMatchGivesEmptyWithTheQuery() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.onQueryChange("zzz")
            settle()

            assertThat(viewModel.results.value).isEqualTo(SearchState.Empty("zzz"))
        }

    @Test
    fun aFailureGivesErrorAndRetrySearchesAgain() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            catalog.error = DataError.Network
            viewModel.onQueryChange("tele")
            settle()
            assertThat(viewModel.results.value).isEqualTo(SearchState.Error(DataError.Network))

            catalog.error = null
            catalog.searchResults["tele"] = tiles
            viewModel.retry()
            runCurrent()

            assertThat(catalog.searchQueries).containsExactly("tele", "tele")
            assertThat(viewModel.results.value).isEqualTo(SearchState.Results(tiles))
        }

    @Test
    fun latestQueryWins() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            catalog.searchResults["tele"] = tiles
            catalog.searchResults["telejournal"] = tiles.take(1)
            viewModel.onQueryChange("tele")
            settle()
            viewModel.onQueryChange("telejournal")
            settle()

            assertThat(catalog.searchQueries).containsExactly("tele", "telejournal").inOrder()
            assertThat(viewModel.results.value).isEqualTo(SearchState.Results(tiles.take(1)))
        }

    @Test
    fun backToAShortQueryGoesIdleAgain() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            catalog.searchResults["te"] = tiles
            viewModel.onQueryChange("te")
            settle()
            assertThat(viewModel.results.value).isInstanceOf(SearchState.Results::class.java)

            viewModel.onQueryChange("t")
            settle()
            assertThat(viewModel.results.value).isEqualTo(SearchState.Idle)
        }
}
