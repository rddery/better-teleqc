package ca.betterteleqc.tv.feature.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import ca.betterteleqc.tv.core.model.QualityCap
import ca.betterteleqc.tv.core.testing.FakeImagesRule
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.pressDpad
import ca.betterteleqc.tv.core.testing.pressDpadUp
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Goldens in `feature/player/src/test/screenshots/`; re-record with `:feature:player:recordRoborazziDebug`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TvTesting.QUALIFIERS, sdk = [35])
class PlayerGoldensTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val images = FakeImagesRule()

    private val harness = PlayerHarness(composeRule)

    private fun capture(name: String) {
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test
    fun controlsVod() {
        harness.show(vodState())
        capture("player_controls_vod")
    }

    @Test
    fun controlsPaused() {
        harness.show(vodState(isPlaying = false))
        composeRule.pressDpadUp()
        capture("player_controls_paused")
    }

    @Test
    fun controlsLive() {
        harness.show(liveState())
        capture("player_controls_live")
    }

    @Test
    fun scrubbing() {
        harness.show(vodState())
        composeRule.pressDpadUp()
        val right = android.view.KeyEvent.KEYCODE_DPAD_RIGHT
        val down = android.view.KeyEvent.ACTION_DOWN
        harness.key(KeyEvent(android.view.KeyEvent(0L, 0L, down, right, 0)))
        (1..SCRUB_REPEATS).forEach {
            harness.key(KeyEvent(android.view.KeyEvent(0L, it * STEP_MS, down, right, it)))
        }
        capture("player_scrubbing")
    }

    @Test
    fun tracksPicker() {
        val subtitles = SampleTracks.subtitles.mapIndexed { i, t -> t.copy(selected = i == 0) }
        harness.show(vodState(tracks = SampleTracks.copy(subtitles = subtitles, quality = QualityCap.Max720p)))
        composeRule.pressDpad(Key.Menu)
        capture("player_tracks_picker")
    }

    @Test
    fun upNext() {
        harness.show(vodState(upNext = UpNext("Le retour", "S1 Épisode 4 · La suite", "https://img/4.jpg", 7)))
        capture("player_up_next")
    }

    @Test
    fun exitAdDialog() {
        harness.show(vodState(inAd = true))
        harness.back()
        harness.back()
        capture("player_exit_ad_dialog")
    }

    @Test
    fun loading() {
        harness.show(PlayerUiState(info = PlayerInfo(title = "Épique", subtitle = "S1 Épisode 3")))
        capture("player_loading")
    }

    @Test
    fun errorNotAvailable() {
        harness.show(
            PlayerUiState(phase = PlayerPhase.Failed(PlayerFailure.NotAvailable), info = PlayerInfo(title = "Épique")),
        )
        capture("player_error_not_available")
    }

    private companion object {
        const val SCRUB_REPEATS = 7
        const val STEP_MS = 300L
    }
}
