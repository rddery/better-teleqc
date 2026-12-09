package ca.betterteleqc.tv.feature.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import ca.betterteleqc.tv.core.model.QualityCap
import ca.betterteleqc.tv.core.testing.FakeImagesRule
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.pressDpad
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadDown
import ca.betterteleqc.tv.core.testing.pressDpadLeft
import ca.betterteleqc.tv.core.testing.pressDpadRight
import ca.betterteleqc.tv.core.testing.pressDpadUp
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
class PlayerControlsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val images = FakeImagesRule()

    private val harness = PlayerHarness(composeRule)

    private fun controlsGone() = composeRule.onNodeWithTag(PlayerTestTags.CONTROLS).assertDoesNotExist()

    private fun controlsShown() = composeRule.onNodeWithTag(PlayerTestTags.CONTROLS).assertExists()

    private fun hideControls() {
        harness.back()
        controlsGone()
    }

    @Test
    fun formatsTimes() {
        assertThat(formatClock(0)).isEqualTo("0:00")
        assertThat(formatClock(65_000)).isEqualTo("1:05")
        assertThat(formatClock(3_605_000)).isEqualTo("1:00:05")
        assertThat(formatClock(-5)).isEqualTo("0:00")
    }

    @Test
    fun controlsShowAtStartWithPlayPauseFocusedAndTimes() {
        harness.show(vodState())
        controlsShown()
        composeRule.onNodeWithTag(PlayerTestTags.PLAY_PAUSE).assertIsFocused()
        composeRule.onNodeWithText("Épique").assertExists()
        composeRule.onNodeWithText("S1 Épisode 3 · Le grand départ").assertExists()
        composeRule.onNodeWithText("10:00").assertExists()
        composeRule.onNodeWithText("45:00").assertExists()
        composeRule.onNodeWithText("Pause").assertExists()
    }

    @Test
    fun pausedShowsPlayLabel() {
        harness.show(vodState(isPlaying = false))
        composeRule.onNodeWithText("Lecture").assertExists()
    }

    @Test
    fun controlsHideFiveSecondsAfterTheLastKeyWhilePlaying() {
        composeRule.mainClock.autoAdvance = false
        harness.show(vodState())
        composeRule.mainClock.advanceTimeBy(4_800)
        controlsShown()
        composeRule.mainClock.advanceTimeBy(400)
        controlsGone()
    }

    @Test
    fun aKeyPressRestartsTheHideTimer() {
        composeRule.mainClock.autoAdvance = false
        harness.show(vodState())
        composeRule.mainClock.advanceTimeBy(4_000)
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.mainClock.advanceTimeBy(2_000)
        controlsShown()
        composeRule.mainClock.advanceTimeBy(4_000)
        controlsGone()
    }

    @Test
    fun controlsStayWhilePaused() {
        composeRule.mainClock.autoAdvance = false
        harness.show(vodState(isPlaying = false))
        composeRule.mainClock.advanceTimeBy(20_000)
        controlsShown()
    }

    @Test
    fun controlsStayWhileBufferingAtStart() {
        composeRule.mainClock.autoAdvance = false
        harness.show(vodState().let { it.copy(playback = it.playback.copy(isPlaying = false, isBuffering = true)) })
        composeRule.mainClock.advanceTimeBy(20_000)
        controlsShown()
        composeRule.onNodeWithTag(PlayerTestTags.BUFFERING).assertExists()
    }

    @Test
    fun okWhenHiddenShowsTheControlsWithoutToggling() {
        harness.show(vodState())
        hideControls()
        composeRule.pressDpadCenter()
        controlsShown()
        composeRule.onNodeWithTag(PlayerTestTags.PLAY_PAUSE).assertIsFocused()
        assertThat(harness.actions).isEmpty()
    }

    @Test
    fun upAndDownWhenHiddenShowTheControls() {
        harness.show(vodState())
        hideControls()
        composeRule.pressDpadUp()
        controlsShown()
        composeRule.onNodeWithTag(PlayerTestTags.PLAY_PAUSE).assertIsFocused()
        hideControls()
        composeRule.pressDpadDown()
        controlsShown()
        assertThat(harness.actions).isEmpty()
    }

    @Test
    fun leftAndRightWhenHiddenSeekAndShowTheControls() {
        harness.show(vodState())
        hideControls()
        composeRule.pressDpadRight()
        controlsShown()
        assertThat(harness.actions).containsExactly(PlayerAction.SeekBy(10_000))
        composeRule.onNodeWithTag(PlayerTestTags.SEEK_BAR).assertIsFocused()
        hideControls()
        composeRule.pressDpadLeft()
        assertThat(harness.actions).containsExactly(PlayerAction.SeekBy(10_000), PlayerAction.SeekBy(-10_000)).inOrder()
    }

    @Test
    fun tapOnTheFocusedBarSeeksTenSeconds() {
        harness.show(vodState())
        composeRule.pressDpadUp()
        composeRule.onNodeWithTag(PlayerTestTags.SEEK_BAR).assertIsFocused()
        composeRule.pressDpadRight()
        composeRule.pressDpadLeft()
        assertThat(harness.actions).containsExactly(PlayerAction.SeekBy(10_000), PlayerAction.SeekBy(-10_000)).inOrder()
    }

    @Test
    fun mediaKeysMapToActionsAtAnyTime() {
        harness.show(vodState())
        hideControls()
        val expected =
            listOf(
                Key.MediaPlayPause to PlayerAction.PlayPause,
                Key.MediaPlay to PlayerAction.Play,
                Key.MediaPause to PlayerAction.Pause,
                Key.MediaRewind to PlayerAction.SeekBy(-10_000),
                Key.MediaFastForward to PlayerAction.SeekBy(10_000),
            )
        expected.forEach { (key, _) -> composeRule.pressDpad(key) }
        assertThat(harness.actions).containsExactlyElementsIn(expected.map { it.second }).inOrder()
    }

    @Test
    fun menuKeyOpensThePicker() {
        harness.show(vodState())
        hideControls()
        composeRule.pressDpad(Key.Menu)
        composeRule.onNodeWithTag(PlayerTestTags.PICKER).assertExists()
    }

    @Test
    fun tracksButtonOpensThePickerAndBackReturnsFocusToIt() {
        harness.show(vodState())
        harness.choose(PlayerTestTags.TRACKS) { composeRule.pressDpadRight() }
        composeRule.onNodeWithTag(PlayerTestTags.PICKER).assertExists()
        composeRule.onNodeWithTag(PlayerTestTags.SUBTITLES_OFF).assertIsFocused()
        harness.back()
        composeRule.onNodeWithTag(PlayerTestTags.PICKER).assertDoesNotExist()
        composeRule.onNodeWithTag(PlayerTestTags.TRACKS).assertIsFocused()
    }

    @Test
    fun pickerFocusStartsOnTheSelectedSubtitle() {
        val tracks =
            SampleTracks.copy(
                subtitles =
                    SampleTracks.subtitles.mapIndexed {
                        i,
                        t,
                        ->
                        t.copy(selected = i == 1)
                    },
            )
        harness.show(vodState(tracks = tracks))
        composeRule.pressDpad(Key.Menu)
        composeRule.onNodeWithTag(PlayerTestTags.subtitle("fr-cc")).assertIsFocused()
    }

    @Test
    fun pickerChoicesEmitActionsAndStayOpen() {
        harness.show(vodState())
        composeRule.pressDpad(Key.Menu)
        harness.choose(PlayerTestTags.subtitle("fr"))
        harness.choose(PlayerTestTags.SUBTITLES_OFF) { composeRule.pressDpadUp() }
        harness.choose(PlayerTestTags.audio("a-ad"))
        harness.choose(PlayerTestTags.quality(QualityCap.Max720p))
        harness.choose(PlayerTestTags.quality(QualityCap.Max480p))
        assertThat(harness.actions)
            .containsExactly(
                PlayerAction.SelectSubtitles("fr"),
                PlayerAction.SelectSubtitles(null),
                PlayerAction.SelectAudio("a-ad"),
                PlayerAction.SelectQuality(QualityCap.Max720p),
                PlayerAction.SelectQuality(QualityCap.Max480p),
            ).inOrder()
        composeRule.onNodeWithTag(PlayerTestTags.PICKER).assertExists()
    }

    @Test
    fun pickerHidesAudioWithASingleTrack() {
        harness.show(vodState(tracks = SampleTracks.copy(audio = SampleTracks.audio.take(1))))
        composeRule.pressDpad(Key.Menu)
        composeRule.onNodeWithText("Audio").assertDoesNotExist()
        composeRule.onNodeWithText("Qualité").assertExists()
    }

    @Test
    fun backClosesThePickerThenHidesControlsThenLeaves() {
        harness.show(vodState())
        composeRule.pressDpad(Key.Menu)
        harness.back()
        composeRule.onNodeWithTag(PlayerTestTags.PICKER).assertDoesNotExist()
        controlsShown()
        assertThat(harness.backs).isEqualTo(0)
        harness.back()
        controlsGone()
        assertThat(harness.backs).isEqualTo(0)
        harness.back()
        assertThat(harness.backs).isEqualTo(1)
    }

    @Test
    fun backDuringAnAdAsksBeforeLeaving() {
        harness.show(vodState(inAd = true))
        composeRule.onNodeWithTag(PlayerTestTags.AD_LABEL).assertExists()
        hideControls()
        harness.back()
        composeRule.onNodeWithTag(PlayerTestTags.EXIT_DIALOG).assertExists()
        composeRule.onNodeWithTag(PlayerTestTags.EXIT_CONTINUE).assertIsFocused()
        assertThat(harness.backs).isEqualTo(0)
        composeRule.pressDpadCenter()
        composeRule.onNodeWithTag(PlayerTestTags.EXIT_DIALOG).assertDoesNotExist()
        assertThat(harness.backs).isEqualTo(0)
        harness.back()
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(PlayerTestTags.EXIT_CONFIRM).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(harness.backs).isEqualTo(1)
    }

    @Test
    fun noSeekingDuringAnAd() {
        harness.show(vodState(inAd = true))
        composeRule.onNodeWithTag(PlayerTestTags.REWIND).assertDoesNotExist()
        composeRule.onNodeWithTag(PlayerTestTags.FORWARD).assertDoesNotExist()
        composeRule.pressDpadUp()
        composeRule.onNodeWithTag(PlayerTestTags.PLAY_PAUSE).assertIsFocused()
        hideControls()
        composeRule.pressDpadRight()
        composeRule.pressDpad(Key.MediaFastForward)
        composeRule.pressDpad(Key.MediaRewind)
        controlsShown()
        assertThat(harness.actions).isEmpty()
    }

    @Test
    fun liveHasABadgeAndNoSeeking() {
        harness.show(liveState())
        composeRule.onNodeWithTag(PlayerTestTags.LIVE_BADGE).assertExists()
        composeRule.onNodeWithText("EN DIRECT").assertExists()
        composeRule.onNodeWithTag(PlayerTestTags.SEEK_BAR).assertDoesNotExist()
        composeRule.onNodeWithTag(PlayerTestTags.FORWARD).assertDoesNotExist()
        hideControls()
        composeRule.pressDpadRight()
        composeRule.pressDpad(Key.MediaFastForward)
        controlsShown()
        assertThat(harness.actions).isEmpty()
        composeRule.pressDpad(Key.MediaPlayPause)
        assertThat(harness.actions).containsExactly(PlayerAction.PlayPause)
    }

    private fun repeatKey(
        key: Int,
        repeat: Int,
        atMs: Long,
        action: Int = android.view.KeyEvent.ACTION_DOWN,
    ) = KeyEvent(android.view.KeyEvent(0L, atMs, action, key, repeat))

    @Test
    fun holdingRightScrubsWithAcceleratingStepsAndSeeksOnceOnRelease() {
        harness.show(vodState())
        composeRule.pressDpadUp()
        composeRule.onNodeWithTag(PlayerTestTags.SEEK_BAR).assertIsFocused()
        val right = android.view.KeyEvent.KEYCODE_DPAD_RIGHT
        harness.key(repeatKey(right, 0, 0))
        (1..SCRUB_REPEATS).forEach { harness.key(repeatKey(right, it, it * REPEAT_INTERVAL_MS)) }
        // 4 steps of 10 s (held < 1.5 s) then 3 steps of 30 s.
        composeRule.onNodeWithTag(PlayerTestTags.SCRUB_BUBBLE).assertTextEquals("12:10")
        assertThat(harness.actions).isEmpty()
        harness.key(repeatKey(right, 0, SCRUB_END_MS, android.view.KeyEvent.ACTION_UP))
        assertThat(harness.actions).containsExactly(PlayerAction.SeekTo(SAMPLE_POSITION_MS + SCRUB_TOTAL_MS))
        composeRule.onNodeWithTag(PlayerTestTags.SCRUB_BUBBLE).assertDoesNotExist()
    }

    @Test
    fun scrubbingIsClampedToTheDuration() {
        harness.show(vodState(positionMs = SAMPLE_DURATION_MS - 5_000))
        composeRule.pressDpadUp()
        val right = android.view.KeyEvent.KEYCODE_DPAD_RIGHT
        harness.key(repeatKey(right, 0, 0))
        harness.key(repeatKey(right, 1, REPEAT_INTERVAL_MS))
        harness.key(repeatKey(right, 0, SCRUB_END_MS, android.view.KeyEvent.ACTION_UP))
        assertThat(harness.actions).containsExactly(PlayerAction.SeekTo(SAMPLE_DURATION_MS))
    }

    @Test
    fun holdingLeftScrubsBackwardsAndClampsAtZero() {
        harness.show(vodState(positionMs = 15_000))
        composeRule.pressDpadUp()
        val left = android.view.KeyEvent.KEYCODE_DPAD_LEFT
        harness.key(repeatKey(left, 0, 0))
        harness.key(repeatKey(left, 1, REPEAT_INTERVAL_MS))
        harness.key(repeatKey(left, 2, 2 * REPEAT_INTERVAL_MS))
        harness.key(repeatKey(left, 0, SCRUB_END_MS, android.view.KeyEvent.ACTION_UP))
        assertThat(harness.actions).containsExactly(PlayerAction.SeekTo(0))
    }

    @Test
    fun upNextCardTakesFocusShowsCountdownAndPlaysNow() {
        harness.show(vodState(upNext = UpNext("Épisode 4", "S1 · La suite", "https://img/4.jpg", countdownSeconds = 7)))
        composeRule.onNodeWithTag(PlayerTestTags.UP_NEXT_PLAY).assertIsFocused()
        composeRule.onNodeWithTag(PlayerTestTags.UP_NEXT_COUNTDOWN).assertTextEquals("Dans 7 s")
        composeRule.onNodeWithText("Épisode 4").assertExists()
        composeRule.pressDpadCenter()
        assertThat(harness.actions).containsExactly(PlayerAction.PlayNextNow)
    }

    @Test
    fun upNextCardWorksWithTheControlsHidden() {
        harness.show(vodState(upNext = UpNext("Épisode 4", null, null, countdownSeconds = null)))
        hideControls()
        composeRule.onNodeWithTag(PlayerTestTags.UP_NEXT).assertExists()
        composeRule.onNodeWithTag(PlayerTestTags.UP_NEXT_COUNTDOWN).assertDoesNotExist()
        composeRule.onNodeWithTag(PlayerTestTags.UP_NEXT_PLAY).assertIsFocused()
        composeRule.pressDpadCenter()
        controlsGone()
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(PlayerTestTags.UP_NEXT_DISMISS).assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(harness.actions).containsExactly(PlayerAction.PlayNextNow, PlayerAction.DismissUpNext).inOrder()
    }

    @Test
    fun upNextAppearingMidPlaybackTakesFocus() {
        harness.show(vodState())
        hideControls()
        harness.update { copy(upNext = UpNext("Épisode 4", null, null, 10)) }
        composeRule.onNodeWithTag(PlayerTestTags.UP_NEXT_PLAY).assertIsFocused()
    }

    @Test
    fun loadingShowsTextAndTitle() {
        harness.show(PlayerUiState(info = PlayerInfo(title = "Épique")))
        composeRule.onNodeWithTag(PlayerTestTags.LOADING).assertExists()
        composeRule.onNodeWithText("Chargement…").assertExists()
        composeRule.onNodeWithText("Épique").assertExists()
        controlsGone()
    }

    @Test
    fun backWhileLoadingLeaves() {
        harness.show(PlayerUiState())
        harness.back()
        assertThat(harness.backs).isEqualTo(1)
    }

    @Test
    fun errorShowsTheMessageFocusesRetryAndRetries() {
        harness.show(
            PlayerUiState(phase = PlayerPhase.Failed(PlayerFailure.NotAvailable), info = PlayerInfo(title = "Épique")),
        )
        composeRule.onNodeWithTag(PlayerTestTags.ERROR).assertTextEquals("Cette vidéo n’est pas offerte en ce moment.")
        composeRule.onNodeWithText("Épique").assertExists()
        composeRule.onNodeWithText("Réessayer").assertIsFocused()
        composeRule.pressDpadCenter()
        assertThat(harness.actions).containsExactly(PlayerAction.Retry)
        composeRule.pressDpadRight()
        composeRule.pressDpadCenter()
        assertThat(harness.backs).isEqualTo(1)
    }

    private companion object {
        const val SCRUB_REPEATS = 7
        const val REPEAT_INTERVAL_MS = 300L
        const val SCRUB_END_MS = 2_400L
        const val SCRUB_TOTAL_MS = 130_000L
    }
}
