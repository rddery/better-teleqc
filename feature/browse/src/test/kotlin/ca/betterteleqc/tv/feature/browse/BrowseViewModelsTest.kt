package ca.betterteleqc.tv.feature.browse

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import ca.betterteleqc.tv.core.data.catalog.CatalogRepository
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.TilePage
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BrowseViewModelsTest {
    @get:Rule
    val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val catalog = FakeCatalogRepository()

    @Test
    fun browseShowsTheCatalogAndRetryForcesARefresh() =
        runTest {
            val viewModel = BrowseViewModel(catalog)
            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(LoadState.Loading)
                catalog.browseState.value = LoadState.Failed(DataError.Network)
                assertThat(awaitItem()).isEqualTo(LoadState.Failed(DataError.Network))

                viewModel.retry()
                testScheduler.runCurrent()
                assertThat(catalog.refreshes).containsExactly("browse")
                val browse = SampleData.browse()
                catalog.browseState.value = LoadState.Ready(browse)

                assertThat(awaitItem()).isEqualTo(LoadState.Ready(browse))
                assertThat(catalog.refreshes).containsExactly("browse")
            }
        }

    // region Showcase

    private fun showcaseViewModel(saved: Map<String, Any?> = emptyMap()) =
        ShowcaseViewModel(SavedStateHandle(mapOf("slug" to "jeunesse") + saved), catalog)

    @Test
    fun showcaseStartsOnTheFeaturedTabWithTheParentsRails() =
        runTest {
            val viewModel = showcaseViewModel()
            val content = SampleData.showcase("jeunesse")
            viewModel.state.test {
                assertThat(awaitItem().page).isEqualTo(LoadState.Loading)
                catalog.showcaseState("jeunesse").value = LoadState.Ready(content)
                val ui = awaitItem()
                assertThat(ui.page).isEqualTo(LoadState.Ready(content))
                assertThat(ui.selectedTab).isNull()
                assertThat(ui.tab).isNull()
            }
        }

    @Test
    fun selectingATabLoadsItsSlugAndSelectingFeaturedGoesBack() =
        runTest {
            val content = SampleData.showcase("jeunesse")
            catalog.showcaseState("jeunesse").value = LoadState.Ready(content)
            val tabContent = SampleData.showcase("jeunesse-5-ans")
            val viewModel = showcaseViewModel()
            viewModel.state.test {
                assertThat(awaitItem().selectedTab).isNull()

                viewModel.selectTab(content.tabs[1])
                assertThat(awaitItem().tab).isEqualTo(LoadState.Loading)
                catalog.showcaseState("jeunesse-5-ans").value = LoadState.Ready(tabContent)
                val ui = awaitItem()
                assertThat(ui.selectedTab).isEqualTo("jeunesse-5-ans")
                assertThat(ui.tab).isEqualTo(LoadState.Ready(tabContent))

                viewModel.selectTab(content.tabs[0])
                val back = awaitItem()
                assertThat(back.selectedTab).isNull()
                assertThat(back.tab).isNull()
            }
        }

    @Test
    fun aPreviousTabsContentNeverShowsUnderANewlyChosenTab() =
        runTest {
            val content = SampleData.showcase("jeunesse")
            catalog.showcaseState("jeunesse").value = LoadState.Ready(content)
            catalog.showcaseState("jeunesse-5-ans").value = LoadState.Ready(SampleData.showcase("jeunesse-5-ans"))
            val viewModel = showcaseViewModel()
            viewModel.state.test {
                skipItems(1)
                viewModel.selectTab(content.tabs[1])
                assertThat(expectMostRecentItem().tab).isInstanceOf(LoadState.Ready::class.java)
                viewModel.selectTab(content.tabs[2])
                val ui = expectMostRecentItem()
                assertThat(ui.selectedTab).isEqualTo("jeunesse-6-12")
                assertThat(ui.tab).isEqualTo(LoadState.Loading)
            }
        }

    @Test
    fun theSelectedTabSurvivesInTheSavedStateAndRetryTabForcesARefresh() =
        runTest {
            val viewModel = showcaseViewModel(mapOf("tab" to "jeunesse-6-12"))
            viewModel.state.test {
                assertThat(awaitItem().selectedTab).isEqualTo("jeunesse-6-12")
                catalog.showcaseState("jeunesse-6-12").value = LoadState.Failed(DataError.Network)
                assertThat(awaitItem().tab).isEqualTo(LoadState.Failed(DataError.Network))
                assertThat(catalog.refreshes).isEmpty()

                viewModel.retryTab()
                testScheduler.runCurrent()
                assertThat(catalog.refreshes).containsExactly("showcase/jeunesse-6-12")
                catalog.showcaseState("jeunesse-6-12").value = LoadState.Ready(SampleData.showcase("jeunesse-6-12"))
                assertThat(expectMostRecentItem().tab).isInstanceOf(LoadState.Ready::class.java)
                assertThat(catalog.refreshes).containsExactly("showcase/jeunesse-6-12")
            }
        }

    @Test
    fun showcaseRetryRefreshesThePage() =
        runTest {
            val viewModel = showcaseViewModel()
            viewModel.state.test {
                skipItems(1)
                viewModel.retry()
                testScheduler.runCurrent()
                expectNoEvents()
                assertThat(catalog.refreshes).containsExactly("showcase/jeunesse")
            }
        }

    // endregion

    // region Product set

    private val requestedPages = mutableListOf<String>()
    private val counting =
        object : CatalogRepository by catalog {
            override suspend fun productSetPage(nextUrl: String): TilePage {
                requestedPages += nextUrl
                return catalog.productSetPage(nextUrl)
            }
        }

    private fun productSetViewModel() = ProductSetViewModel(SavedStateHandle(mapOf("slug" to "cine")), counting)

    private fun threePages() {
        catalog.productSetState("cine").value = LoadState.Ready(SampleData.tilePage("cine", 1, 8, nextUrl = "p2"))
        catalog.pages["p2"] = SampleData.tilePage("cine", 2, 8, nextUrl = "p3")
        catalog.pages["p3"] = SampleData.tilePage("cine", 3, 4, nextUrl = null)
    }

    private fun LoadState<ProductSetUi>.ui() = (this as LoadState.Ready).value

    @Test
    fun productSetFirstPageThenNextPagesAccumulateUntilTheLast() =
        runTest {
            threePages()
            val viewModel = productSetViewModel()
            viewModel.state.test {
                val first = awaitItem().ui()
                assertThat(first.tiles).hasSize(8)
                assertThat(first.title).isEqualTo("Collection cine")
                assertThat(first.hasMore).isTrue()

                viewModel.loadMore()
                assertThat(expectMostRecentItem().ui().tiles).hasSize(16)
                viewModel.loadMore()
                val last = expectMostRecentItem().ui()
                assertThat(last.tiles).hasSize(20)
                assertThat(last.hasMore).isFalse()
                assertThat(last.isLoadingMore).isFalse()
                assertThat(requestedPages).containsExactly("p2", "p3").inOrder()

                viewModel.loadMore()
                expectNoEvents()
                assertThat(requestedPages).hasSize(2)
            }
        }

    @Test
    fun theSameNextUrlIsNeverRequestedTwiceWhileInFlight() =
        runTest {
            threePages()
            val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val slow =
                object : CatalogRepository by catalog {
                    override suspend fun productSetPage(nextUrl: String): TilePage {
                        requestedPages += nextUrl
                        gate.await()
                        return catalog.productSetPage(nextUrl)
                    }
                }
            val viewModel = ProductSetViewModel(SavedStateHandle(mapOf("slug" to "cine")), slow)
            viewModel.state.test {
                skipItems(1)
                viewModel.loadMore()
                viewModel.loadMore()
                viewModel.loadMore()
                assertThat(expectMostRecentItem().ui().isLoadingMore).isTrue()
                gate.complete(Unit)
                assertThat(expectMostRecentItem().ui().tiles).hasSize(16)
                assertThat(requestedPages).containsExactly("p2")
            }
        }

    @Test
    fun failedPageShowsAnErrorThenRetryLoadsIt() =
        runTest {
            threePages()
            val viewModel = productSetViewModel()
            viewModel.state.test {
                skipItems(1)
                catalog.error = DataError.Network
                viewModel.loadMore()
                val failed = expectMostRecentItem().ui()
                assertThat(failed.loadMoreError).isEqualTo(DataError.Network)
                assertThat(failed.tiles).hasSize(8)
                assertThat(failed.hasMore).isTrue()

                // Focus moving around the last rows must not hammer a failing endpoint.
                viewModel.loadMore()
                assertThat(requestedPages).containsExactly("p2")

                catalog.error = null
                viewModel.retryLoadMore()
                val ok = expectMostRecentItem().ui()
                assertThat(ok.loadMoreError).isNull()
                assertThat(ok.tiles).hasSize(16)
                assertThat(requestedPages).containsExactly("p2", "p2")
            }
        }

    @Test
    fun productSetRetryForcesARefreshAndRefreshedFirstPageStartsOver() =
        runTest {
            threePages()
            val viewModel = productSetViewModel()
            viewModel.state.test {
                skipItems(1)
                viewModel.loadMore()
                assertThat(expectMostRecentItem().ui().tiles).hasSize(16)

                viewModel.retry()
                testScheduler.runCurrent()
                assertThat(catalog.refreshes).containsExactly("productSet/cine")
                catalog.productSetState("cine").value =
                    LoadState.Ready(SampleData.tilePage("cine", 1, 6, nextUrl = "p2"))
                val ui = expectMostRecentItem().ui()
                assertThat(ui.tiles).hasSize(6)
                assertThat(catalog.refreshes).containsExactly("productSet/cine")
            }
        }

    @Test
    fun productSetFailureIsExposed() =
        runTest {
            val viewModel = productSetViewModel()
            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(LoadState.Loading)
                catalog.productSetState("cine").value = LoadState.Failed(DataError.NotFound)
                assertThat(awaitItem()).isEqualTo(LoadState.Failed(DataError.NotFound))
                viewModel.loadMore()
                expectNoEvents()
            }
        }

    // endregion
}
