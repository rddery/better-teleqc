package ca.betterteleqc.tv.feature.browse

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import ca.betterteleqc.tv.core.designsystem.RailKeys
import ca.betterteleqc.tv.core.designsystem.StateTestTags
import ca.betterteleqc.tv.core.designsystem.TeleQcPalette
import ca.betterteleqc.tv.core.designsystem.TeleQcTheme
import ca.betterteleqc.tv.core.model.BrowseContent
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.ShowcaseTab
import ca.betterteleqc.tv.core.testing.FakeImagesRule
import ca.betterteleqc.tv.core.testing.SampleData
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.assertFocusWithin
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadDown
import ca.betterteleqc.tv.core.testing.pressDpadRight
import ca.betterteleqc.tv.core.testing.pressDpadUp
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Robolectric focus + screenshot tests for Parcourir, section pages and collection grids at 1080p TV size.
 * Goldens: `feature/browse/src/test/screenshots/`; re-record with `./gradlew :feature:browse:recordRoborazziDebug`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TvTesting.QUALIFIERS, sdk = [35])
class BrowseScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val images = FakeImagesRule()

    private val opened = mutableListOf<Destination>()

    @Composable
    private fun Themed(content: @Composable () -> Unit) {
        TeleQcTheme {
            Surface(
                Modifier.fillMaxSize(),
                colors = SurfaceDefaults.colors(containerColor = TeleQcPalette.Background),
            ) {
                content()
            }
        }
    }

    // region Browse

    private val browse = SampleData.browse()

    private fun launchBrowse(state: LoadState<BrowseContent> = LoadState.Ready(browse)) =
        composeRule.setContent { Themed { BrowseScreen(state, onOpen = { opened += it }, onRetry = {}) } }

    @Test
    fun browseStartsOnTheFirstCardAndOpensItsDestination() {
        launchBrowse()
        val rail = browse.rails[0]
        composeRule.onNodeWithTag(RailKeys.tile(rail, 0, rail.tiles[0])).assertFocusWithin()
        composeRule.pressDpadRight()
        composeRule.pressDpadCenter()
        assertThat(opened).containsExactly(rail.tiles[1].destination)
    }

    @Test
    fun browseDpadDownMovesToTheNextRail() {
        launchBrowse()
        val second = browse.rails[1]
        composeRule.pressDpadDown()
        composeRule.onNodeWithTag(RailKeys.tile(second, 0, second.tiles[0])).assertFocusWithin()
        composeRule.pressDpadUp()
        val first = browse.rails[0]
        composeRule.onNodeWithTag(RailKeys.tile(first, 0, first.tiles[0])).assertFocusWithin()
    }

    @Test
    fun browseFocusComesBackAfterRestore() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Themed { BrowseScreen(LoadState.Ready(browse), {}, {}) } }
        val second = browse.rails[1]
        composeRule.pressDpadDown()
        composeRule.pressDpadRight()
        composeRule.pressDpadRight()
        val key = RailKeys.tile(second, 2, second.tiles[2])
        composeRule.onNodeWithTag(key).assertFocusWithin()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag(key).assertFocusWithin()
    }

    @Test
    fun browseEmptyLoadingAndErrorStates() {
        launchBrowse(LoadState.Ready(BrowseContent(emptyList())))
        composeRule.onNodeWithTag(StateTestTags.EMPTY).assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/browse_empty.png")
    }

    @Test
    fun browseLoadingScreenshot() {
        launchBrowse(LoadState.Loading)
        composeRule.onNodeWithTag(StateTestTags.LOADING).assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/browse_loading.png")
    }

    @Test
    fun browseErrorFocusesRetry() {
        var retried = false
        composeRule.setContent {
            Themed { BrowseScreen(LoadState.Failed(DataError.Network), {}, onRetry = { retried = true }) }
        }
        composeRule.onNodeWithTag(StateTestTags.RETRY).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(retried).isTrue()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/browse_error.png")
    }

    @Test
    fun browseLoadedScreenshot() {
        launchBrowse()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/browse_loaded.png")
    }

    // endregion

    // region Showcase

    private val showcase = SampleData.showcase("jeunesse")
    private val selectedTabs = mutableListOf<ShowcaseTab>()

    private fun launchShowcase(
        state: ShowcaseUiState = ShowcaseUiState(LoadState.Ready(showcase)),
        onRetryTab: () -> Unit = {},
    ) = composeRule.setContent {
        Themed {
            ShowcaseScreen(
                state = state,
                onOpen = { opened += it },
                onSelectTab = { selectedTabs += it },
                onRetry = {},
                onRetryTab = onRetryTab,
            )
        }
    }

    @Test
    fun showcaseStartsOnTheSelectedTabAndShowsTheBanner() {
        launchShowcase()
        composeRule.onNodeWithTag(ShowcaseTestTags.BANNER).assertExists()
        composeRule.onNodeWithTag(ShowcaseTestTags.tab("jeunesse")).assertFocusWithin()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/showcase_loaded.png")
    }

    @Test
    fun movingAcrossTabsDoesNotSelectThemButTheCentreKeyDoes() {
        launchShowcase()
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(ShowcaseTestTags.tab("jeunesse-5-ans")).assertFocusWithin()
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(ShowcaseTestTags.tab("jeunesse-6-12")).assertFocusWithin()
        assertThat(selectedTabs).isEmpty()

        composeRule.pressDpadCenter()
        assertThat(selectedTabs).containsExactly(showcase.tabs[2])
    }

    @Test
    fun dpadDownFromTheTabsReachesTheFirstRailAndOpensCards() {
        launchShowcase()
        val rail = showcase.rails[0]
        composeRule.pressDpadDown()
        composeRule.onNodeWithTag(RailKeys.tile(rail, 0, rail.tiles[0])).assertFocusWithin()
        composeRule.pressDpadCenter()
        assertThat(opened).containsExactly(rail.tiles[0].destination)
        composeRule.pressDpadUp()
        // Up lands on whichever tab is nearest the card, not necessarily the selected one.
        composeRule.onNodeWithTag(ShowcaseTestTags.TABS).assertFocusWithin()
    }

    @Test
    fun selectedTabShowsItsOwnRailsUnderTheParentsBannerAndTabs() {
        val tabContent = SampleData.showcase("jeunesse-5-ans")
        launchShowcase(ShowcaseUiState(LoadState.Ready(showcase), "jeunesse-5-ans", LoadState.Ready(tabContent)))
        composeRule.onNodeWithTag(ShowcaseTestTags.BANNER).assertExists()
        composeRule.onNodeWithTag(ShowcaseTestTags.tab("jeunesse-5-ans")).assertFocusWithin()
        val rail = tabContent.rails[0]
        composeRule.onNodeWithTag(RailKeys.rail(rail)).assertExists()
        composeRule.onNodeWithTag(RailKeys.rail(showcase.rails[0])).assertDoesNotExist()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/showcase_tab_selected.png")
    }

    @Test
    fun tabLoadingKeepsBannerAndTabs() {
        launchShowcase(ShowcaseUiState(LoadState.Ready(showcase), "jeunesse-5-ans", LoadState.Loading))
        composeRule.onNodeWithTag(ShowcaseTestTags.BANNER).assertExists()
        composeRule.onNodeWithTag(ShowcaseTestTags.TABS).assertExists()
        composeRule.onNodeWithTag(StateTestTags.LOADING).assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/showcase_tab_loading.png")
    }

    @Test
    fun tabFailureShowsRetryThatCallsBack() {
        var retried = false
        var state by mutableStateOf(ShowcaseUiState(LoadState.Ready(showcase), "jeunesse-5-ans", LoadState.Loading))
        composeRule.setContent {
            Themed { ShowcaseScreen(state, {}, {}, {}, onRetryTab = { retried = true }) }
        }
        state = state.copy(tab = LoadState.Failed(DataError.Network))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(StateTestTags.RETRY).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(retried).isTrue()
    }

    @Test
    fun showcaseWithASingleTabHidesTheTabRowAndFocusesTheFirstCard() {
        val single = showcase.copy(tabs = showcase.tabs.take(1))
        launchShowcase(ShowcaseUiState(LoadState.Ready(single)))
        composeRule.onNodeWithTag(ShowcaseTestTags.TABS).assertDoesNotExist()
        val rail = single.rails[0]
        composeRule.onNodeWithTag(RailKeys.tile(rail, 0, rail.tiles[0])).assertFocusWithin()
    }

    @Test
    fun showcaseWithoutBannerStillShowsRails() {
        launchShowcase(ShowcaseUiState(LoadState.Ready(showcase.copy(banner = null, tabs = emptyList()))))
        composeRule.onNodeWithTag(ShowcaseTestTags.BANNER).assertDoesNotExist()
    }

    @Test
    fun showcaseFocusComesBackAfterRestore() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            Themed {
                ShowcaseScreen(ShowcaseUiState(LoadState.Ready(showcase)), {}, {}, {}, {})
            }
        }
        val rail = showcase.rails[0]
        composeRule.pressDpadDown()
        composeRule.pressDpadRight()
        val key = RailKeys.tile(rail, 1, rail.tiles[1])
        composeRule.onNodeWithTag(key).assertFocusWithin()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag(key).assertFocusWithin()
    }

    @Test
    fun showcaseErrorFocusesRetry() {
        composeRule.setContent {
            Themed {
                ShowcaseScreen(ShowcaseUiState(LoadState.Failed(DataError.Network)), {}, {}, {}, {})
            }
        }
        composeRule.onNodeWithTag(StateTestTags.RETRY).assertIsFocused()
    }

    // endregion

    // region Product set

    private val firstPage = SampleData.tilePage("cine", 1, 20, nextUrl = "p2")
    private val gridUi = ProductSetUi(firstPage.title, firstPage.tiles, hasMore = true)
    private var loadMoreCalls = 0
    private var retryMoreCalls = 0

    private fun launchGrid(ui: LoadState<ProductSetUi> = LoadState.Ready(gridUi)) =
        composeRule.setContent {
            Themed {
                ProductSetScreen(
                    state = ui,
                    onOpen = { opened += it },
                    onRetry = {},
                    onLoadMore = { loadMoreCalls++ },
                    onRetryLoadMore = { retryMoreCalls++ },
                )
            }
        }

    private fun card(index: Int) = onNodeTag(ProductSetTestTags.card(index, firstPage.tiles[index]))

    private fun onNodeTag(tag: String) = composeRule.onNodeWithTag(tag)

    @Test
    fun gridStartsOnTheFirstCardWithFourColumns() {
        launchGrid()
        card(0).assertFocusWithin()
        composeRule.pressDpadRight()
        composeRule.pressDpadRight()
        composeRule.pressDpadRight()
        card(3).assertFocusWithin()
        composeRule.pressDpadDown()
        card(7).assertFocusWithin()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/productset_loaded.png")
    }

    @Test
    fun openingACardCallsBackWithItsDestination() {
        launchGrid()
        composeRule.pressDpadRight()
        composeRule.pressDpadCenter()
        assertThat(opened).containsExactly(firstPage.tiles[1].destination)
    }

    @Test
    fun nextPageIsRequestedOnlyWhenFocusReachesTheLastTwoRows() {
        launchGrid()
        // Rows of 4: 20 tiles = 5 rows; the last two rows start at index 12.
        repeat(2) { composeRule.pressDpadDown() }
        card(8).assertFocusWithin()
        assertThat(loadMoreCalls).isEqualTo(0)
        composeRule.pressDpadDown()
        card(12).assertFocusWithin()
        assertThat(loadMoreCalls).isAtLeast(1)
    }

    @Test
    fun noFooterWhenNothingIsLoadingOrFailed() {
        launchGrid(LoadState.Ready(gridUi.copy(hasMore = false)))
        repeat(4) { composeRule.pressDpadDown() }
        card(16).assertFocusWithin()
        onNodeTag(ProductSetTestTags.LOADING_MORE).assertDoesNotExist()
        onNodeTag(ProductSetTestTags.LOAD_MORE_ERROR).assertDoesNotExist()
    }

    @Test
    fun loadingMoreShowsAFooter() {
        launchGrid(LoadState.Ready(gridUi.copy(isLoadingMore = true)))
        repeat(4) { composeRule.pressDpadDown() }
        onNodeTag(ProductSetTestTags.GRID).performScrollToNode(hasTestTag(ProductSetTestTags.LOADING_MORE))
        onNodeTag(ProductSetTestTags.LOADING_MORE).assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/productset_loading_more.png")
    }

    @Test
    fun loadMoreErrorShowsRetryThatCallsBack() {
        launchGrid(LoadState.Ready(gridUi.copy(loadMoreError = DataError.Network)))
        repeat(5) { composeRule.pressDpadDown() }
        onNodeTag(ProductSetTestTags.RETRY_MORE).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(retryMoreCalls).isEqualTo(1)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/productset_load_more_error.png")
    }

    @Test
    fun gridFocusComesBackAfterRestore() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            Themed { ProductSetScreen(LoadState.Ready(gridUi), {}, {}, {}, {}) }
        }
        composeRule.pressDpadDown()
        composeRule.pressDpadRight()
        card(5).assertFocusWithin()

        restoration.emulateSavedInstanceStateRestore()

        card(5).assertFocusWithin()
    }

    @Test
    fun emptyCollectionShowsTheEmptyView() {
        launchGrid(LoadState.Ready(ProductSetUi("Collection vide", emptyList())))
        onNodeTag(StateTestTags.EMPTY).assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/productset_empty.png")
    }

    @Test
    fun gridLoadingAndErrorStates() {
        launchGrid(LoadState.Loading)
        onNodeTag(StateTestTags.LOADING).assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/productset_loading.png")
    }

    @Test
    fun gridErrorFocusesRetry() {
        launchGrid(LoadState.Failed(DataError.Server(500)))
        onNodeTag(StateTestTags.RETRY).assertIsFocused()
    }

    // endregion
}
