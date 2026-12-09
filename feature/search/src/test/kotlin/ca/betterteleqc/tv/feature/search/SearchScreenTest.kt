package ca.betterteleqc.tv.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.tv.material3.MaterialTheme
import ca.betterteleqc.tv.core.designsystem.TeleQcTheme
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.testing.FakeImagesRule
import ca.betterteleqc.tv.core.testing.SampleData
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.assertFocusWithin
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadDown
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TvTesting.QUALIFIERS, sdk = [35])
class SearchScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val images = FakeImagesRule()

    private val tiles = SampleData.tiles("telejournal", 9)
    private val opened = mutableListOf<Destination>()
    private val queries = mutableListOf<String>()
    private var retries = 0

    /** Plays the ViewModel's role for the query, so typing on the keyboard can be driven end to end. */
    @Composable
    private fun Screen(
        initialQuery: String = "",
        results: SearchState = SearchState.Idle,
    ) {
        var query by remember { mutableStateOf(initialQuery) }
        TeleQcTheme {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                SearchScreen(
                    query = query,
                    results = results,
                    onQueryChange = {
                        query = it
                        queries += it
                    },
                    onRetry = { retries++ },
                    onOpen = { opened += it },
                )
            }
        }
    }

    private fun key(label: String) = composeRule.onNodeWithTag(SearchTestTags.key(label))

    private fun result(index: Int) = composeRule.onNodeWithTag(SearchTestTags.result(tiles[index].id))

    private fun moveRightToTheLastColumn() = repeat(6) { composeRule.pressDpadRight() }

    @Test
    fun initialFocusIsOnTheAKey() {
        composeRule.setContent { Screen() }
        key("A").assertIsFocused()
    }

    @Test
    fun typingOnTheKeysUpdatesTheQuery() {
        composeRule.setContent { Screen() }
        composeRule.pressDpadCenter() // A
        composeRule.pressDpadRight()
        composeRule.pressDpadCenter() // B
        composeRule.onNodeWithTag(SearchTestTags.QUERY).assertTextEquals("ab")
        assertThat(queries).containsExactly("a", "ab").inOrder()
    }

    @Test
    fun spaceBackspaceAndClearEditTheQuery() {
        composeRule.setContent { Screen(initialQuery = "tele") }
        repeat(6) { composeRule.pressDpadDown() } // from A down to the action row
        composeRule.onNodeWithTag(SearchTestTags.SPACE).assertIsFocused()
        composeRule.pressDpadCenter()
        composeRule.onNodeWithTag(SearchTestTags.QUERY).assertTextEquals("tele ")

        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(SearchTestTags.BACKSPACE).assertIsFocused()
        composeRule.onNodeWithContentDescription("Effacer le dernier caractère").assertIsDisplayed()
        composeRule.pressDpadCenter()
        composeRule.onNodeWithTag(SearchTestTags.QUERY).assertTextEquals("tele")

        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(SearchTestTags.CLEAR).assertIsFocused()
        composeRule.pressDpadCenter()
        composeRule.onNodeWithText("Rechercher une émission").assertIsDisplayed()
    }

    @Test
    fun accentedLettersAreOnTheKeyboard() {
        composeRule.setContent { Screen() }
        key("É").assertIsDisplayed()
        key("Ç").assertIsDisplayed()
        key("0").assertIsDisplayed()
    }

    @Test
    fun rightFromTheLastColumnEntersTheResultsAndLeftComesBackToTheSameKey() {
        composeRule.setContent { Screen("tele", SearchState.Results(tiles)) }
        composeRule.pressDpadDown() // H
        moveRightToTheLastColumn() // N
        key("N").assertIsFocused()

        composeRule.pressDpadRight()
        result(0).assertFocusWithin()

        composeRule.pressDpadLeft()
        key("N").assertIsFocused()
    }

    @Test
    fun resultsMoveWithTheDpad() {
        composeRule.setContent { Screen("tele", SearchState.Results(tiles)) }
        moveRightToTheLastColumn()
        composeRule.pressDpadRight()
        result(0).assertFocusWithin()
        composeRule.pressDpadRight()
        result(1).assertFocusWithin()
    }

    @Test
    fun openingAResultCallsOnOpen() {
        composeRule.setContent { Screen("tele", SearchState.Results(tiles)) }
        moveRightToTheLastColumn()
        composeRule.pressDpadRight()
        composeRule.pressDpadRight()
        composeRule.pressDpadCenter()
        assertThat(opened).containsExactly(tiles[1].destination)
    }

    @Test
    fun focusComesBackToTheOpenedResultAfterTheScreenIsRestored() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Screen("tele", SearchState.Results(tiles)) }
        moveRightToTheLastColumn()
        composeRule.pressDpadRight()
        composeRule.pressDpadRight()
        result(1).assertFocusWithin()

        restoration.emulateSavedInstanceStateRestore()

        result(1).assertFocusWithin()
    }

    @Test
    fun idleShowsTheHint() {
        composeRule.setContent { Screen() }
        composeRule.onNodeWithText("Tapez au moins 2 lettres").assertIsDisplayed()
    }

    @Test
    fun emptyShowsTheQuery() {
        composeRule.setContent { Screen("zzz", SearchState.Empty("zzz")) }
        composeRule.onNodeWithText("Aucun résultat pour « zzz »").assertIsDisplayed()
    }

    @Test
    fun errorShowsRetryWithoutTakingFocusFromTheKeyboard() {
        composeRule.setContent { Screen("tele", SearchState.Error(DataError.Network)) }
        key("A").assertIsFocused()
        moveRightToTheLastColumn()
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(SearchTestTags.RETRY).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(retries).isEqualTo(1)
    }

    @Test
    fun screenshotIdle() {
        composeRule.setContent { Screen() }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/search_idle.png")
    }

    @Test
    fun screenshotResultsWithAFocusedCard() {
        composeRule.setContent { Screen("tele", SearchState.Results(tiles)) }
        moveRightToTheLastColumn()
        composeRule.pressDpadRight()
        result(0).assertFocusWithin()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/search_results.png")
    }

    @Test
    fun screenshotLoading() {
        composeRule.setContent { Screen("tele", SearchState.Loading) }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/search_loading.png")
    }

    @Test
    fun screenshotEmpty() {
        composeRule.setContent { Screen("zzz", SearchState.Empty("zzz")) }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/search_empty.png")
    }

    @Test
    fun screenshotError() {
        composeRule.setContent { Screen("tele", SearchState.Error(DataError.Network)) }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/search_error.png")
    }
}
