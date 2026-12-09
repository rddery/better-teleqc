package ca.betterteleqc.tv.feature.player

import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyPress
import ca.betterteleqc.tv.core.designsystem.TeleQcTheme
import ca.betterteleqc.tv.core.model.QualityCap
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadDown

internal const val SAMPLE_POSITION_MS = 600_000L
internal const val SAMPLE_DURATION_MS = 2_700_000L

internal val SampleTracks =
    TrackMenu(
        subtitles =
            listOf(
                TrackOption("fr", "Français", "fr", selected = false),
                TrackOption("fr-cc", "Français (malentendants)", "fr", selected = false, isAccessibility = true),
            ),
        audio =
            listOf(
                TrackOption("a-fr", "Français", "fr", selected = true),
                TrackOption("a-ad", "Vidéodescription", "fr", selected = false, isAccessibility = true),
            ),
        quality = QualityCap.Auto,
    )

internal fun vodState(
    isPlaying: Boolean = true,
    positionMs: Long = SAMPLE_POSITION_MS,
    inAd: Boolean = false,
    tracks: TrackMenu = SampleTracks,
    upNext: UpNext? = null,
) = PlayerUiState(
    phase = PlayerPhase.Ready,
    info = PlayerInfo(title = "Épique", subtitle = "S1 Épisode 3 · Le grand départ"),
    playback =
        PlaybackStatus(
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = SAMPLE_DURATION_MS,
            bufferedMs = positionMs + 300_000,
        ),
    timeline =
        Timeline(
            adBreaks =
                listOf(
                    AdBreakMark(0, 30_000),
                    AdBreakMark(900_000, 30_000),
                    AdBreakMark(1_800_000, 30_000),
                ),
            inAd = inAd,
        ),
    tracks = tracks,
    upNext = upNext,
)

internal fun liveState() =
    PlayerUiState(
        phase = PlayerPhase.Ready,
        info = PlayerInfo(title = "Télé-Québec", subtitle = "En direct", isLive = true),
        playback = PlaybackStatus(isPlaying = true),
    )

internal fun fakeVideo(): @androidx.compose.runtime.Composable () -> Unit =
    {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF39507A), Color(0xFF1A2236)))),
        )
    }

/** Drives [PlayerContent] with a mutable state, a recording action list and a controllable Back dispatcher. */
internal class PlayerHarness(
    private val rule: ComposeContentTestRule,
) {
    val actions = mutableListOf<PlayerAction>()
    var backs = 0
    var state by mutableStateOf(vodState())
    private lateinit var dispatcher: OnBackPressedDispatcher

    fun show(initial: PlayerUiState) {
        state = initial
        rule.setContent {
            dispatcher = (LocalActivity.current as ComponentActivity).onBackPressedDispatcher
            TeleQcTheme {
                PlayerContent(
                    state = state,
                    onAction = { actions += it },
                    onBack = { backs++ },
                    video = fakeVideo(),
                )
            }
        }
        rule.waitForIdle()
    }

    fun back() {
        rule.runOnIdle { dispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    fun update(change: PlayerUiState.() -> PlayerUiState) {
        state = state.change()
        rule.waitForIdle()
    }

    /** Moves focus with [step] (Down by default) until [tag] is focused, then presses OK. */
    fun choose(
        tag: String,
        step: () -> Unit = { rule.pressDpadDown() },
    ) {
        repeat(MAX_STEPS) {
            if (!isFocused(tag)) step()
        }
        rule.onNodeWithTag(tag).assertIsFocused()
        rule.pressDpadCenter()
    }

    private fun isFocused(tag: String): Boolean = runCatching { rule.onNodeWithTag(tag).assertIsFocused() }.isSuccess

    @OptIn(ExperimentalTestApi::class)
    fun key(event: KeyEvent) {
        rule.onRoot().performKeyPress(event)
        rule.waitForIdle()
    }

    private companion object {
        const val MAX_STEPS = 12
    }
}
