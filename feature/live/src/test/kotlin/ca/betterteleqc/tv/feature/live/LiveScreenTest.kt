package ca.betterteleqc.tv.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.tv.material3.MaterialTheme
import ca.betterteleqc.tv.core.designsystem.TeleQcTheme
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.LiveChannel
import ca.betterteleqc.tv.core.model.LiveSchedule
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.testing.FakeImagesRule
import ca.betterteleqc.tv.core.testing.SampleData
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadDown
import ca.betterteleqc.tv.core.testing.pressDpadRight
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TvTesting.QUALIFIERS, sdk = [35])
class LiveScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val images = FakeImagesRule()

    private val tq = SampleData.liveSchedule(LiveChannel.TeleQuebec)
    private val jeunesse = SampleData.liveSchedule(LiveChannel.Jeunesse)
    private val loaded: LiveState =
        mapOf(LiveChannel.TeleQuebec to LoadState.Ready(tq), LiveChannel.Jeunesse to LoadState.Ready(jeunesse))
    private val withShow = tq.copy(now = tq.now.copy(productSlug = "telejournal"))

    private val watched = mutableListOf<LiveSchedule>()
    private val opened = mutableListOf<Destination>()
    private val retried = mutableListOf<LiveChannel>()

    @Composable
    private fun Screen(state: LiveState) {
        TeleQcTheme {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                LiveScreen(
                    state = state,
                    onWatch = { watched += it },
                    onOpen = { opened += it },
                    onRetry = { retried += it },
                )
            }
        }
    }

    @Test
    fun initialFocusIsOnTheFirstChannel() {
        composeRule.setContent { Screen(loaded) }
        composeRule.onNodeWithTag(LiveTestTags.card(LiveChannel.TeleQuebec)).assertIsFocused()
    }

    @Test
    fun showsProgrammeAndNextInQuebecTime() {
        composeRule.setContent { Screen(loaded) }
        composeRule.onAllNodesWithText("EN DIRECT", useUnmergedTree = true).assertCountEquals(2)
        composeRule.onAllNodesWithText("Le téléjournal", useUnmergedTree = true).assertCountEquals(2)
        composeRule.onAllNodesWithText("Édition du soir", useUnmergedTree = true).assertCountEquals(2)
        // 2026-12-09T21:00Z is 16:00 in Québec.
        composeRule.onAllNodesWithText("À suivre · 16:00 Ciné-club", useUnmergedTree = true).assertCountEquals(2)
    }

    @Test
    fun rightMovesToTheSecondChannelAndSelectWatchesIt() {
        composeRule.setContent { Screen(loaded) }
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(LiveTestTags.card(LiveChannel.Jeunesse)).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(watched).containsExactly(jeunesse)
    }

    @Test
    fun showButtonOpensTheProduct() {
        composeRule.setContent { Screen(loaded + (LiveChannel.TeleQuebec to LoadState.Ready(withShow))) }
        composeRule.pressDpadDown()
        composeRule.onNodeWithTag(LiveTestTags.show(LiveChannel.TeleQuebec)).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(opened).containsExactly(Destination.Product("telejournal"))
    }

    @Test
    fun failedChannelRetriesWhileTheOtherStillPlays() {
        composeRule.setContent { Screen(loaded + (LiveChannel.Jeunesse to LoadState.Failed(DataError.Network))) }
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(LiveTestTags.card(LiveChannel.Jeunesse)).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(retried).containsExactly(LiveChannel.Jeunesse)
        assertThat(watched).isEmpty()
    }

    @Test
    fun loadingChannelShowsSkeletonAndFocusGoesToTheReadyOne() {
        val state =
            mapOf(LiveChannel.TeleQuebec to LoadState.Loading, LiveChannel.Jeunesse to LoadState.Ready(jeunesse))
        composeRule.setContent { Screen(state) }
        composeRule.onNodeWithTag(LiveTestTags.loading(LiveChannel.TeleQuebec)).assertIsDisplayed()
        composeRule.onNodeWithTag(LiveTestTags.card(LiveChannel.Jeunesse)).assertIsFocused()
    }

    @Test
    fun focusComesBackToTheSecondChannelAfterRestore() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Screen(loaded) }
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(LiveTestTags.card(LiveChannel.Jeunesse)).assertIsFocused()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithTag(LiveTestTags.card(LiveChannel.Jeunesse)).assertIsFocused()
    }

    @Test
    fun screenshotLoaded() {
        composeRule.setContent { Screen(loaded) }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/live_loaded.png")
    }

    @Test
    fun screenshotSecondFocusedWithShowButton() {
        composeRule.setContent { Screen(loaded + (LiveChannel.TeleQuebec to LoadState.Ready(withShow))) }
        composeRule.pressDpadRight()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/live_second_focused_show_button.png")
    }

    @Test
    fun screenshotOneChannelInError() {
        composeRule.setContent { Screen(loaded + (LiveChannel.Jeunesse to LoadState.Failed(DataError.Network))) }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/live_error.png")
    }

    @Test
    fun screenshotLoading() {
        composeRule.setContent {
            Screen(mapOf(LiveChannel.TeleQuebec to LoadState.Loading, LiveChannel.Jeunesse to LoadState.Loading))
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/live_loading.png")
    }
}
