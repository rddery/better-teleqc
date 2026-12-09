package ca.betterteleqc.tv.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.tv.material3.MaterialTheme
import ca.betterteleqc.tv.core.designsystem.TeleQcTheme
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import ca.betterteleqc.tv.core.testing.FakePlaybackPreferencesRepository
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadDown
import ca.betterteleqc.tv.core.testing.pressDpadUp
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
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
    private val preferences = FakePlaybackPreferencesRepository()

    private fun tag(item: SettingsItem) = SettingsTestTags.item(item)

    /** Presses Down from the first row until [item] (rows are in enum order). */
    private fun moveTo(item: SettingsItem) {
        repeat(item.ordinal) { composeRule.pressDpadDown() }
        composeRule.onNodeWithTag(tag(item)).assertIsFocused()
    }

    /** Plays the ViewModel's role for the confirmation flow, so the screen can be driven end to end. */
    @Composable
    private fun Screen(
        initial: SettingsUiState = SettingsUiState(),
        lab: Boolean = false,
    ) {
        val state = remember { mutableStateOf(initial) }
        val current by preferences.current.collectAsState()
        TeleQcTheme {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                SettingsScreen(
                    state = state.value.copy(preferences = current),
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
                    onCyclePreference = { item -> runBlocking { preferences.update { it.cycled(item) } } },
                )
            }
        }
    }

    @Test
    fun initialFocusIsOnTheFirstPlaybackSetting() {
        composeRule.setContent { Screen() }
        composeRule.onNodeWithTag(tag(SettingsItem.Subtitles)).assertIsFocused()
        composeRule.onNodeWithTag(SettingsTestTags.PLAYBACK_HEADER).assertIsDisplayed()
        composeRule.onNodeWithText("Version 0.4.0").assertDoesNotExist()
    }

    @Test
    fun aboutShowsTheVersion() {
        composeRule.setContent { Screen() }
        moveTo(SettingsItem.About)
        composeRule.onNodeWithText("Version 0.4.0").assertIsDisplayed()
    }

    @Test
    fun panelFollowsFocus() {
        composeRule.setContent { Screen() }
        moveTo(SettingsItem.Licenses)
        composeRule.onNodeWithText("Room", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Version 0.4.0").assertDoesNotExist()
    }

    @Test
    fun clearNeedsTwoPresses() {
        composeRule.setContent { Screen() }
        moveTo(SettingsItem.ClearHistory)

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
        moveTo(SettingsItem.ClearFavorites)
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
        moveTo(SettingsItem.PlaybackLab)
        composeRule.pressDpadCenter()
        assertThat(labOpened).isEqualTo(1)
    }

    @Test
    fun rowsShowTheCurrentValues() {
        composeRule.setContent { Screen() }

        fun value(item: SettingsItem) = composeRule.onNodeWithTag(SettingsTestTags.value(item), useUnmergedTree = true)
        value(SettingsItem.Subtitles).assertTextEquals("Désactivés")
        value(SettingsItem.DescribedVideo).assertTextEquals("Désactivée")
        value(SettingsItem.Quality).assertTextEquals("Automatique")
        value(SettingsItem.Autoplay).assertTextEquals("Activé")
    }

    @Test
    fun okOnSubtitlesTogglesAndWritesTheRepository() {
        composeRule.setContent { Screen() }
        composeRule.pressDpadCenter()
        assertThat(preferences.current.value.subtitlesEnabled).isTrue()
        composeRule
            .onNodeWithTag(SettingsTestTags.value(SettingsItem.Subtitles), useUnmergedTree = true)
            .assertTextEquals("Activés")
        composeRule.onNodeWithTag(tag(SettingsItem.Subtitles)).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(preferences.current.value.subtitlesEnabled).isFalse()
    }

    @Test
    fun okOnDescribedVideoAndAutoplayToggle() {
        composeRule.setContent { Screen() }
        moveTo(SettingsItem.DescribedVideo)
        composeRule.pressDpadCenter()
        composeRule.pressDpadDown()
        composeRule.pressDpadDown()
        composeRule.onNodeWithTag(tag(SettingsItem.Autoplay)).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(preferences.current.value)
            .isEqualTo(PlaybackPreferences(describedVideo = true, autoplayNext = false))
    }

    @Test
    fun okOnQualityCyclesThroughTheCaps() {
        composeRule.setContent { Screen() }
        moveTo(SettingsItem.Quality)
        val seen = mutableListOf<QualityCap>()
        repeat(3) {
            composeRule.pressDpadCenter()
            seen += preferences.current.value.quality
        }
        assertThat(seen).containsExactly(QualityCap.Max720p, QualityCap.Max480p, QualityCap.Auto).inOrder()
        composeRule.onNodeWithTag(tag(SettingsItem.Quality)).assertIsFocused()
    }

    @Test
    fun detailPanelShowsTheValueOfTheFocusedSetting() {
        composeRule.setContent { Screen() }
        moveTo(SettingsItem.Quality)
        composeRule.pressDpadCenter()
        composeRule.onNodeWithText("Appuyez sur OK pour changer.").assertIsDisplayed()
        composeRule
            .onNodeWithTag(SettingsTestTags.value(SettingsItem.Quality) + "_detail")
            .assertTextEquals("720p maximum")
    }

    @Test
    fun screenshotPlaybackSettings() {
        preferences.current.value = PlaybackPreferences(subtitlesEnabled = true, quality = QualityCap.Max720p)
        composeRule.setContent { Screen() }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings_playback.png")
    }

    @Test
    fun screenshotQualityFocused() {
        composeRule.setContent { Screen() }
        moveTo(SettingsItem.Quality)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings_playback_quality.png")
    }

    @Test
    fun screenshotAbout() {
        composeRule.setContent { Screen() }
        moveTo(SettingsItem.About)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings_about.png")
    }

    @Test
    fun screenshotLicences() {
        composeRule.setContent { Screen() }
        moveTo(SettingsItem.Licenses)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings_licences.png")
    }

    @Test
    fun screenshotConfirmState() {
        composeRule.setContent { Screen() }
        moveTo(SettingsItem.ClearHistory)
        composeRule.pressDpadCenter()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings_confirm.png")
    }

    @Test
    fun screenshotDebugEntryVisible() {
        composeRule.setContent { Screen(lab = true) }
        moveTo(SettingsItem.PlaybackLab)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings_debug_entry.png")
    }
}
