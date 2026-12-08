package ca.betterteleqc.tv

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import ca.betterteleqc.tv.core.testing.pressDpadRight
import ca.betterteleqc.tv.feature.home.HomeTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumented smoke test: runs on the CI Android TV emulator matrix (cannot run in the cloud container). */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun firstCardIsFocusedAndDpadRightMovesFocus() {
        composeRule.onNodeWithTag(HomeTestTags.card(HomeItems[0].id)).assertIsFocused()
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(HomeTestTags.card(HomeItems[1].id)).assertIsFocused()
    }
}
