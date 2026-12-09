package ca.betterteleqc.tv

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import ca.betterteleqc.tv.core.testing.pressDpadRight
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented smoke test on the CI Android TV emulator matrix (it cannot run in the cloud container).
 * It talks to the real backend, so it only checks what holds with or without content: the shell starts,
 * something has focus, Back reaches the tab bar and the D-pad moves along it.
 */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun backReachesTheTabBarAndDpadRightMovesAlongIt() {
        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodes(hasTestTag(AppTestTags.NAV_BAR)).fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithTag(AppTestTags.tab(TopLevelTab.Home)).assertIsFocused()

        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(AppTestTags.tab(TopLevelTab.Browse)).assertIsFocused()
    }

    private companion object {
        const val TIMEOUT_MS = 30_000L
    }
}
