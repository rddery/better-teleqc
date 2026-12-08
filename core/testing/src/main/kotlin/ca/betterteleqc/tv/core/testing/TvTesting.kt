package ca.betterteleqc.tv.core.testing

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey

/**
 * Robolectric qualifiers for a 1080p TV: 960x540 dp at xhdpi (2x = 1920x1080 px), landscape,
 * `television` UI mode. Qualifier order matters (size, orientation, ui mode, density).
 * Use: `@Config(qualifiers = TvTesting.QUALIFIERS)`.
 */
object TvTesting {
    const val QUALIFIERS = "w960dp-h540dp-land-television-xhdpi"
}

/** Sends [key] through the root as a remote would, then waits for the UI to settle. */
fun ComposeContentTestRule.pressDpad(key: Key) {
    onRoot().performKeyInput { pressKey(key) }
    waitForIdle()
}

fun ComposeContentTestRule.pressDpadRight() = pressDpad(Key.DirectionRight)

fun ComposeContentTestRule.pressDpadLeft() = pressDpad(Key.DirectionLeft)

fun ComposeContentTestRule.pressDpadDown() = pressDpad(Key.DirectionDown)

fun ComposeContentTestRule.pressDpadUp() = pressDpad(Key.DirectionUp)

fun ComposeContentTestRule.pressDpadCenter() = pressDpad(Key.DirectionCenter)
