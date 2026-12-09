package ca.betterteleqc.tv

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import ca.betterteleqc.tv.core.model.LiveChannel
import ca.betterteleqc.tv.core.testing.FakeImagesRule
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.assertFocusWithin
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadDown
import ca.betterteleqc.tv.core.testing.pressDpadRight
import ca.betterteleqc.tv.core.testing.pressDpadUp
import ca.betterteleqc.tv.feature.browse.ShowcaseTestTags
import ca.betterteleqc.tv.feature.live.LiveTestTags
import ca.betterteleqc.tv.feature.player.PlaybackLabTestTags
import ca.betterteleqc.tv.feature.settings.SettingsItem
import ca.betterteleqc.tv.feature.settings.SettingsTestTags
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The whole app on Robolectric: real ViewModels, repositories, cache and Room, with the captured feeds served
 * instead of the network ([FixtureNetworkModule]). Checks the shell: tabs, Back, routing and focus return.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = TvTesting.QUALIFIERS, sdk = [35])
class AppNavigationTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val images = FakeImagesRule()

    @get:Rule(order = 2)
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun waitForTag(tag: String) =
        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
        }

    private fun waitForText(text: String) =
        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }

    private fun waitForHome() {
        waitForTag(HERO_BUTTON)
        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun back() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    /** From Home's hero: up to the bar, then right [steps] tabs and open it. */
    private fun openTabFromHome(steps: Int) {
        composeRule.pressDpadUp()
        composeRule.onNodeWithTag(AppTestTags.tab(TopLevelTab.Home)).assertIsFocused()
        repeat(steps) { composeRule.pressDpadRight() }
        composeRule.pressDpadCenter()
    }

    private fun focusedDescription(): String? =
        composeRule
            .onNode(isFocused())
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.ContentDescription)
            ?.joinToString()

    @Test
    fun startsOnHomeWithTheBarAndTheHeroButtonFocused() {
        waitForHome()
        composeRule.onNodeWithTag(AppTestTags.NAV_BAR).assertExists()
        composeRule.onNodeWithTag(HERO_BUTTON).assertIsFocused()
        // CMS rails from the captured home page, local rails absent while empty.
        waitForText("Ciné-cadeau")
    }

    @Test
    fun theJeunesseTabOpensTheSectionAndBackReturnsToTheBarThenHome() {
        waitForHome()
        openTabFromHome(steps = TopLevelTab.Jeunesse.ordinal)
        waitForTag(ShowcaseTestTags.BANNER)
        composeRule.onNodeWithTag(AppTestTags.NAV_BAR).assertExists()

        back()
        composeRule.onNodeWithTag(AppTestTags.tab(TopLevelTab.Jeunesse)).assertIsFocused()

        back()
        waitForHome()
        composeRule.onNodeWithTag(AppTestTags.tab(TopLevelTab.Home)).assertExists()
        composeRule
            .onAllNodes(
                hasTestTag(ShowcaseTestTags.BANNER),
            ).fetchSemanticsNodes()
            .let { assertThat(it).isEmpty() }
    }

    @Test
    fun backOnHomeGoesToTheBarThenLeavesTheApp() {
        waitForHome()
        back()
        composeRule.onNodeWithTag(AppTestTags.tab(TopLevelTab.Home)).assertIsFocused()
        assertThat(composeRule.activity.isFinishing).isFalse()

        back()
        assertThat(composeRule.activity.isFinishing).isTrue()
    }

    @Test
    fun openingACardHidesTheBarAndBackReturnsFocusToThatCard() {
        waitForHome()
        waitForText("Ciné-cadeau")
        composeRule.pressDpadDown()
        val card = checkNotNull(focusedDescription()) { "a card should have focus under the hero" }

        composeRule.pressDpadCenter()
        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodes(hasTestTag(AppTestTags.NAV_BAR)).fetchSemanticsNodes().isEmpty()
        }

        back()
        waitForTag(AppTestTags.NAV_BAR)
        composeRule.waitUntil(TIMEOUT_MS) { focusedDescription() == card }
    }

    @Test
    fun liveTabShowsBothChannelsFromTheSchedule() {
        waitForHome()
        openTabFromHome(steps = TopLevelTab.Live.ordinal)
        LiveChannel.entries.forEach { waitForTag(LiveTestTags.card(it)) }
        composeRule.onNodeWithTag(LiveTestTags.card(LiveChannel.TeleQuebec)).assertFocusWithin()
    }

    @Test
    fun debugSettingsOpenThePlaybackLab() {
        assertThat(BuildConfig.DEBUG).isTrue()
        waitForHome()
        openTabFromHome(steps = TopLevelTab.Settings.ordinal)
        val lab = SettingsTestTags.item(SettingsItem.PlaybackLab)
        waitForTag(lab)
        composeRule.onNodeWithTag(lab).performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.pressDpadCenter()
        waitForTag(PlaybackLabTestTags.entry(0))
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L

        /** `HomeTestTags.HERO_BUTTON` (internal to :feature:home). */
        const val HERO_BUTTON = "home_hero_button"
    }
}
