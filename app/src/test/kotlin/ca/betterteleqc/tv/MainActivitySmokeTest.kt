package ca.betterteleqc.tv

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadRight
import ca.betterteleqc.tv.feature.home.HomeTestTags
import ca.betterteleqc.tv.feature.player.PlaybackLabTestTags
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Launches the real [MainActivity] with the real Hilt application class from the manifest
 * ([BetterTeleQcApp]); no test application or Hilt test rule is needed until a test has to
 * replace a binding (then switch to `@HiltAndroidTest` + `HiltTestApplication`).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TvTesting.QUALIFIERS, sdk = [35])
class MainActivitySmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchesWithFirstHomeCardFocused() {
        composeRule.onNodeWithTag(HomeTestTags.card(HomeItems[0].id)).assertIsFocused()
    }

    @Test
    fun dpadRightMovesFocusToSecondCard() {
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(HomeTestTags.card(HomeItems[1].id)).assertIsFocused()
    }

    @Test
    fun debugBuildOpensThePlaybackLabFromTheFirstCard() {
        assertThat(BuildConfig.DEBUG).isTrue()
        assertThat(HomeItems[0].id).isEqualTo("labo")
        composeRule.pressDpadCenter()
        composeRule.onNodeWithTag(PlaybackLabTestTags.entry(0)).assertIsFocused()
    }
}
