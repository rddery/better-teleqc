package ca.betterteleqc.tv.feature.player

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import ca.betterteleqc.tv.core.designsystem.TeleQcTheme
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadDown
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Goldens in `feature/player/src/test/screenshots/`.
 * Re-record with `./gradlew :feature:player:recordRoborazziDebug`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TvTesting.QUALIFIERS, sdk = [35])
class PlayerScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun labFocusesTheFirstStreamAndPlaysTheSelectedOne() {
        val played = mutableListOf<PlayerRoute>()
        composeRule.setContent { TeleQcTheme { PlaybackLabScreen(onPlay = { played += it }) } }
        composeRule.onNodeWithTag(PlaybackLabTestTags.entry(0)).assertIsFocused()

        composeRule.pressDpadDown()
        composeRule.onNodeWithTag(PlaybackLabTestTags.entry(1)).assertIsFocused()
        composeRule.pressDpadCenter()

        assertThat(played).containsExactly(PlaybackLabEntries[1].route)
        assertThat(played.single().isLive).isTrue()
        assertThat(played.single().adConfigId).isNull()
    }

    @Test
    fun screenshotLab() {
        composeRule.setContent { TeleQcTheme { PlaybackLabScreen(onPlay = {}) } }
        composeRule.onNodeWithTag(PlaybackLabTestTags.entry(0)).assertIsFocused()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/playback_lab.png")
    }

    @Test
    fun geoErrorFocusesRetry() {
        var retried = 0
        composeRule.setContent {
            TeleQcTheme { PlayerError(PlayerFailure.GeoBlocked, onRetry = { retried++ }, onBack = {}) }
        }
        composeRule.onNodeWithTag(PlayerTestTags.ERROR).assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/player_error_geo.png")
        composeRule.pressDpadCenter()
        assertThat(retried).isEqualTo(1)
    }
}
