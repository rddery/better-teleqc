package ca.betterteleqc.tv.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.tv.material3.MaterialTheme
import ca.betterteleqc.tv.core.designsystem.TeleQcTheme
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadDown
import ca.betterteleqc.tv.core.testing.pressDpadUp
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
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val cleared = mutableListOf<ClearAction>()
    private var resets = 0
    private var labOpened = 0

    private fun tag(item: SettingsItem) = SettingsTestTags.item(item)

    /** Plays the ViewModel's role for the confirmation flow, so the screen can be driven end to end. */
    @Composable
    private fun Screen(
        initial: SettingsUiState = SettingsUiState(),
        lab: Boolean = false,
    ) {
        val state = remember { mutableStateOf(initial) }
        TeleQcTheme {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                SettingsScreen(
                    state = state.value,
                    appVersion = "0.4.0",
                    onClear = { action ->
                        if (state.value.pending == action) {
                            cleared += action
                            state.value = SettingsUiState(done = action)
                        } else {
                            state.value = SettingsUiState(pending = action)
                        }
                    },
                    onReset = {
                        resets++
                        state.value = SettingsUiState()
                    },
                    onOpenPlaybackLab = if (lab) ({ labOpened++ }) else null,
                )
            }
        }
    }

    @Test
    fun initialFocusIsOnTheFirstItemAndAboutShowsTheVersion() {
        composeRule.setContent { Screen() }
        composeRule.onNodeWithTag(tag(SettingsItem.About)).assertIsFocused()
        composeRule.onNodeWithText("Version 0.4.0").assertIsDisplayed()
    }

    @Test
    fun panelFollowsFocus() {
        composeRule.setContent { Screen() }
        composeRule.pressDpadDown()
        composeRule.onNodeWithTag(tag(SettingsItem.Licenses)).assertIsFocused()
        composeRule.onNodeWithText("Room", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Version 0.4.0").assertDoesNotExist()
    }

    @Test
    fun clearNeedsTwoPresses() {
        composeRule.setContent { Screen() }
        composeRule.pressDpadDown()
        composeRule.pressDpadDown()
        composeRule.onNodeWithTag(tag(SettingsItem.ClearHistory)).assertIsFocused()

        composeRule.pressDpadCenter()
        composeRule.onNodeWithText("Confirmer ?").assertIsDisplayed()
        composeRule.onNodeWithTag(tag(SettingsItem.ClearHistory)).assertIsFocused()
        assertThat(cleared).isEmpty()

        composeRule.pressDpadCenter()
        assertThat(cleared).containsExactly(ClearAction.History)
        composeRule.onNodeWithTag(SettingsTestTags.DONE).assertIsDisplayed()
        composeRule.onNodeWithText("Confirmer ?").assertDoesNotExist()
    }

    @Test
    fun movingAwayCancelsTheConfirmation() {
        composeRule.setContent { Screen() }
        repeat(3) { composeRule.pressDpadDown() }
        composeRule.onNodeWithTag(tag(SettingsItem.ClearFavorites)).assertIsFocused()
        composeRule.pressDpadCenter()
        composeRule.onNodeWithText("Confirmer ?").assertIsDisplayed()

        composeRule.pressDpadUp()
        composeRule.onNodeWithText("Confirmer ?").assertDoesNotExist()
        composeRule.pressDpadDown()
        composeRule.pressDpadCenter()
        assertThat(cleared).isEmpty()
    }

    @Test
    fun debugEntryIsHiddenWithoutTheCallback() {
        composeRule.setContent { Screen(lab = false) }
        composeRule.onNodeWithTag(tag(SettingsItem.PlaybackLab)).assertDoesNotExist()
    }

    @Test
    fun debugEntryCallsTheCallback() {
        composeRule.setContent { Screen(lab = true) }
        repeat(4) { composeRule.pressDpadDown() }
        composeRule.onNodeWithTag(tag(SettingsItem.PlaybackLab)).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(labOpened).isEqualTo(1)
    }

    @Test
    fun screenshotAbout() {
        composeRule.setContent { Screen() }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings_about.png")
    }

    @Test
    fun screenshotLicences() {
        composeRule.setContent { Screen() }
        composeRule.pressDpadDown()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings_licences.png")
    }

    @Test
    fun screenshotConfirmState() {
        composeRule.setContent { Screen() }
        repeat(2) { composeRule.pressDpadDown() }
        composeRule.pressDpadCenter()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings_confirm.png")
    }

    @Test
    fun screenshotDebugEntryVisible() {
        composeRule.setContent { Screen(lab = true) }
        repeat(4) { composeRule.pressDpadDown() }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings_debug_entry.png")
    }
}
