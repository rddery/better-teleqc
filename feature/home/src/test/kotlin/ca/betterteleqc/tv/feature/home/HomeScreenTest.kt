package ca.betterteleqc.tv.feature.home

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import ca.betterteleqc.tv.core.designsystem.TeleQcTheme
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.pressDpadLeft
import ca.betterteleqc.tv.core.testing.pressDpadRight
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Robolectric focus + screenshot tests at 1080p TV size.
 *
 * Goldens live in `feature/home/src/test/screenshots/`. After an intended UI change re-record with
 * `./gradlew :feature:home:recordRoborazziDebug` (or `./gradlew recordRoborazziDebug` for all modules)
 * and commit the PNGs. `verifyRoborazziDebug` (part of `ciCheck`) fails when an image differs.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TvTesting.QUALIFIERS, sdk = [35])
class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val first = HomeTestTags.card(HomePlaceholderItems[0].id)
    private val second = HomeTestTags.card(HomePlaceholderItems[1].id)

    private fun launch() = composeRule.setContent { TeleQcTheme { HomeScreen() } }

    @Test
    fun runsWithTvQualifiers() {
        val config = ApplicationProvider.getApplicationContext<Context>().resources.configuration
        assertThat(config.uiMode and Configuration.UI_MODE_TYPE_MASK).isEqualTo(Configuration.UI_MODE_TYPE_TELEVISION)
        assertThat(config.screenWidthDp).isEqualTo(960)
        assertThat(config.screenHeightDp).isEqualTo(540)
        assertThat(config.orientation).isEqualTo(Configuration.ORIENTATION_LANDSCAPE)
    }

    @Test
    fun initialFocusIsOnFirstCard() {
        launch()
        composeRule.onNodeWithTag(first).assertIsFocused()
    }

    @Test
    fun dpadRightMovesFocusToSecondCard() {
        launch()
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(second).assertIsFocused()
    }

    @Test
    fun dpadLeftAtFirstCardKeepsFocusInRail() {
        launch()
        composeRule.pressDpadLeft()
        composeRule.onNodeWithTag(first).assertIsFocused()
    }

    @Test
    fun screenshotFirstCardFocused() {
        launch()
        composeRule.onNodeWithTag(first).assertIsFocused()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_first_card_focused.png")
    }
}
