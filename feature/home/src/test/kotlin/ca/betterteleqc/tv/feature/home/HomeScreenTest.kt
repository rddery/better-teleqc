package ca.betterteleqc.tv.feature.home

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import ca.betterteleqc.tv.core.designsystem.RailKeys
import ca.betterteleqc.tv.core.designsystem.StateTestTags
import ca.betterteleqc.tv.core.designsystem.TeleQcPalette
import ca.betterteleqc.tv.core.designsystem.TeleQcTheme
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.HomeContent
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.testing.FakeImagesRule
import ca.betterteleqc.tv.core.testing.SampleData
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.assertFocusWithin
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadDown
import ca.betterteleqc.tv.core.testing.pressDpadLeft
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
 * Robolectric focus + screenshot tests for Accueil at 1080p TV size. Goldens live in
 * `feature/home/src/test/screenshots/`; re-record with `./gradlew :feature:home:recordRoborazziDebug`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TvTesting.QUALIFIERS, sdk = [35])
class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val images = FakeImagesRule()

    private val home = SampleData.home()
    private val opened = mutableListOf<Destination>()

    @Composable
    private fun Screen(
        state: LoadState<HomeContent>,
        onRetry: () -> Unit = {},
    ) {
        TeleQcTheme {
            Surface(
                Modifier.fillMaxSize(),
                colors = SurfaceDefaults.colors(containerColor = TeleQcPalette.Background),
            ) {
                HomeScreen(state, onOpen = { opened += it }, onRetry = onRetry)
            }
        }
    }

    private fun launch(state: LoadState<HomeContent> = LoadState.Ready(home)) = composeRule.setContent { Screen(state) }

    @Test
    fun runsWithTvQualifiers() {
        val config = ApplicationProvider.getApplicationContext<Context>().resources.configuration
        assertThat(config.uiMode and Configuration.UI_MODE_TYPE_MASK).isEqualTo(Configuration.UI_MODE_TYPE_TELEVISION)
        assertThat(config.screenWidthDp).isEqualTo(960)
    }

    @Test
    fun initialFocusIsTheHeroButton() {
        launch()
        composeRule.onNodeWithTag(HomeTestTags.HERO_BUTTON).assertIsFocused()
        composeRule.onNodeWithTag(HomeTestTags.HERO_POSITION).assertTextEquals("1 / 3")
    }

    @Test
    fun leftAndRightSwitchTheHeroTileAndStopAtTheEnds() {
        launch()
        composeRule.pressDpadLeft()
        composeRule.onNodeWithTag(HomeTestTags.HERO_POSITION).assertTextEquals("1 / 3")
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(HomeTestTags.HERO_POSITION).assertTextEquals("2 / 3")
        composeRule.onNodeWithText("En vedette 2").assertExists()
        composeRule.pressDpadRight()
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(HomeTestTags.HERO_POSITION).assertTextEquals("3 / 3")
        composeRule.onNodeWithTag(HomeTestTags.HERO_BUTTON).assertIsFocused()
    }

    @Test
    fun heroButtonOpensTheCurrentHeroTile() {
        launch()
        composeRule.pressDpadRight()
        composeRule.pressDpadCenter()
        assertThat(opened).containsExactly(home.hero[1].destination)
    }

    @Test
    fun heroButtonUsesThePlayLabelWhenThereIsOne() {
        val hero = home.hero.first().copy(playLabel = "Regarder S19 Épisode 13")
        launch(LoadState.Ready(home.copy(hero = listOf(hero))))
        composeRule.onNodeWithText("Regarder S19 Épisode 13").assertExists()
        composeRule.onNodeWithTag(HomeTestTags.HERO_POSITION).assertDoesNotExist()
    }

    @Test
    fun dpadDownMovesFromHeroToFirstRailAndBackUp() {
        launch()
        val continueRail = home.rails[0]
        composeRule.pressDpadDown()
        composeRule.onNodeWithTag(RailKeys.tile(continueRail, 0, continueRail.tiles[0])).assertFocusWithin()
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(RailKeys.tile(continueRail, 1, continueRail.tiles[1])).assertFocusWithin()
        composeRule.pressDpadUp()
        composeRule.onNodeWithTag(HomeTestTags.HERO_BUTTON).assertIsFocused()
    }

    @Test
    fun openingACardAndSeeAllCallBackWithDestinations() {
        launch()
        val rail = home.rails[1]
        composeRule.pressDpadDown()
        composeRule.pressDpadDown()
        composeRule.onNodeWithTag(RailKeys.tile(rail, 0, rail.tiles[0])).assertFocusWithin()
        composeRule.pressDpadCenter()
        assertThat(opened.last()).isEqualTo(rail.tiles[0].destination)
        repeat(rail.tiles.size) { composeRule.pressDpadRight() }
        composeRule.onNodeWithTag(RailKeys.seeAll(rail)).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(opened.last()).isEqualTo(rail.seeAll)
    }

    @Test
    fun withoutHeroFocusStartsOnTheFirstCard() {
        launch(LoadState.Ready(home.copy(hero = emptyList())))
        composeRule.onNodeWithTag(HomeTestTags.HERO).assertDoesNotExist()
        val rail = home.rails[0]
        composeRule.onNodeWithTag(RailKeys.tile(rail, 0, rail.tiles[0])).assertFocusWithin()
    }

    @Test
    fun focusComesBackToTheSameCardAfterTheScreenIsRestored() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Screen(LoadState.Ready(home)) }
        val rail = home.rails[1]
        composeRule.pressDpadDown()
        composeRule.pressDpadDown()
        composeRule.pressDpadRight()
        composeRule.pressDpadRight()
        val third = RailKeys.tile(rail, 2, rail.tiles[2])
        composeRule.onNodeWithTag(third).assertFocusWithin()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag(third).assertFocusWithin()
    }

    @Test
    fun emptyHomeShowsTheEmptyView() {
        launch(LoadState.Ready(HomeContent(emptyList(), emptyList())))
        composeRule.onNodeWithTag(StateTestTags.EMPTY).assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_empty.png")
    }

    @Test
    fun errorFocusesRetryAndRetryCallsBack() {
        var retried = false
        composeRule.setContent { Screen(LoadState.Failed(DataError.Network), onRetry = { retried = true }) }
        composeRule.onNodeWithTag(StateTestTags.RETRY).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(retried).isTrue()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_error.png")
    }

    @Test
    fun cachedContentStaysWithOfflineNoticeWhenRefreshFails() {
        launch(LoadState.Ready(home, refreshError = DataError.Network))
        composeRule.onNodeWithTag(StateTestTags.STALE).assertExists()
        composeRule.onNodeWithTag(HomeTestTags.HERO_BUTTON).assertIsFocused()
    }

    @Test
    fun screenshotLoading() {
        launch(LoadState.Loading)
        composeRule.onNodeWithTag(StateTestTags.LOADING).assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_loading.png")
    }

    @Test
    fun screenshotHeroFocused() {
        launch()
        composeRule.onNodeWithTag(HomeTestTags.HERO_BUTTON).assertIsFocused()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_hero_focused.png")
    }

    @Test
    fun screenshotRailsScrolled() {
        launch()
        composeRule.pressDpadDown()
        composeRule.pressDpadDown()
        composeRule.pressDpadDown()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_rails_scrolled.png")
    }
}
