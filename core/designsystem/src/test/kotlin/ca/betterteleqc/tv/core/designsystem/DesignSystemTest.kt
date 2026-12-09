package ca.betterteleqc.tv.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.tv.material3.Surface
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.Rail
import ca.betterteleqc.tv.core.testing.FakeImagesRule
import ca.betterteleqc.tv.core.testing.SampleData
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.assertFocusWithin
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadDown
import ca.betterteleqc.tv.core.testing.pressDpadRight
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
class DesignSystemTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val images = FakeImagesRule()

    private val home = SampleData.home()
    private val posters = home.rails[1]
    private val large = home.rails[2]

    @Composable
    private fun Rails(
        rails: List<Rail>,
        memory: FocusMemory = rememberFocusMemory(),
        onClick: (String) -> Unit = {},
    ) {
        TeleQcTheme {
            Surface(Modifier.fillMaxSize()) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.l),
                ) {
                    rails.forEach { rail ->
                        TileRail(
                            rail,
                            onTileClick = { onClick(it.id) },
                            onSeeAll = { onClick("see-all/${it.slug}") },
                            focusMemory = memory,
                        )
                    }
                }
            }
            RestoreFocus(memory, ready = true, fallbackKey = RailKeys.first(rails.first()))
        }
    }

    @Test
    fun railsStartOnTheFirstCardAndMoveWithTheDpad() {
        composeRule.setContent { Rails(listOf(posters, large)) }
        composeRule.onNodeWithTag(RailKeys.tile(posters, 0, posters.tiles[0])).assertFocusWithin()

        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(RailKeys.tile(posters, 1, posters.tiles[1])).assertFocusWithin()

        composeRule.pressDpadDown()
        composeRule.pressDpadRight()
        composeRule.pressDpadUp()
        // Back in the first rail: focus returns to the card it left, not the one above.
        composeRule.onNodeWithTag(RailKeys.tile(posters, 1, posters.tiles[1])).assertFocusWithin()
    }

    @Test
    fun seeAllCardEndsARailThatHasMore() {
        val clicks = mutableListOf<String>()
        composeRule.setContent {
            Rails(
                listOf(posters.copy(tiles = posters.tiles.take(2))),
                onClick = { clicks += it },
            )
        }
        composeRule.pressDpadRight()
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(RailKeys.seeAll(posters)).assertIsFocused()
        // TV cards and buttons react to the remote's centre key, not to touch.
        composeRule.pressDpadCenter()
        assertThat(clicks).containsExactly("see-all/cine-cadeau")
    }

    @Test
    fun focusComesBackToTheSameCardAfterTheScreenIsRestored() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Rails(listOf(posters, large)) }
        composeRule.pressDpadDown()
        composeRule.pressDpadRight()
        composeRule.pressDpadRight()
        val third = RailKeys.tile(large, 2, large.tiles[2])
        composeRule.onNodeWithTag(third).assertFocusWithin()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag(third).assertFocusWithin()
    }

    @Test
    fun screenshotRails() {
        composeRule.setContent { Rails(home.rails) }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/rails_first_card_focused.png")
    }

    @Test
    fun screenshotFeaturedAndCharacters() {
        composeRule.setContent { Rails(home.rails.drop(3)) }
        composeRule.pressDpadDown()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/rails_featured_characters.png")
    }

    @Test
    fun errorFocusesRetry() {
        var retried = false
        composeRule.setContent {
            TeleQcTheme {
                Surface(Modifier.fillMaxSize()) {
                    LoadStateContent(LoadState.Failed(DataError.Network), onRetry = { retried = true }) {}
                }
            }
        }
        composeRule.onNodeWithTag(StateTestTags.RETRY).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(retried).isTrue()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/state_error_network.png")
    }

    @Test
    fun screenshotLoading() {
        composeRule.setContent {
            TeleQcTheme { Surface(Modifier.fillMaxSize()) { LoadStateContent(LoadState.Loading, onRetry = {}) {} } }
        }
        composeRule.onNodeWithTag(StateTestTags.LOADING).assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/state_loading.png")
    }

    @Test
    fun staleContentShowsTheOfflineNotice() {
        composeRule.setContent {
            TeleQcTheme {
                Surface(Modifier.fillMaxSize()) {
                    LoadStateContent(
                        LoadState.Ready(home, refreshError = DataError.Network),
                        onRetry = {},
                    ) { Rails(it.rails.take(2)) }
                }
            }
        }
        composeRule.onNodeWithTag(StateTestTags.STALE).assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/state_stale.png")
    }

    @Test
    fun accentColourParsing() {
        assertThat("#7A59DA".toColorOrNull()).isNotNull()
        assertThat("rouge".toColorOrNull()).isNull()
    }
}
