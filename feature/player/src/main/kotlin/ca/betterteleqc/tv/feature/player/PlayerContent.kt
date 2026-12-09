package ca.betterteleqc.tv.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TeleQcPalette
import ca.betterteleqc.tv.core.designsystem.TvSafeArea
import kotlinx.coroutines.delay

/** How long the controls stay after the last key while playing. */
internal const val CONTROLS_HIDE_DELAY_MS = 5_000L

private val UpNextAboveControls = 150.dp

/**
 * Stateless player screen: draws [state] over [video] (the surface, supplied by the caller so tests need no
 * ExoPlayer) and reports what the viewer asks for through [onAction]. [onBack] leaves the player.
 *
 * Keys: see [handlePlayerKey]. Back (in order): closes the track picker, hides the controls, asks to quit during
 * an ad, then calls [onBack].
 */
@Composable
fun PlayerContent(
    state: PlayerUiState,
    onAction: (PlayerAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    video: @Composable () -> Unit = {},
) {
    val chrome = remember { PlayerChrome() }
    val ready = state.phase == PlayerPhase.Ready
    BackHandler {
        when {
            chrome.pickerOpen -> chrome.closePicker()
            chrome.exitDialog -> chrome.closeExitDialog()
            ready && chrome.controlsVisible -> chrome.hide()
            ready && state.timeline.inAd -> chrome.openExitDialog()
            else -> onBack()
        }
    }
    AutoHide(state, chrome)
    val rootFocus = remember { FocusRequester() }
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { handlePlayerKey(it, state, chrome, onAction) }
            .focusRequester(rootFocus)
            .focusable(),
    ) {
        val failed = state.phase as? PlayerPhase.Failed
        if (failed != null) {
            PlayerError(
                failed.failure,
                onRetry = { onAction(PlayerAction.Retry) },
                onBack = onBack,
                title = state.info.title,
            )
        } else {
            VideoLayer(state, chrome, video, rootFocus, onAction)
        }
        if (ready && chrome.pickerOpen) TrackPicker(state.tracks, onAction)
        if (ready && chrome.exitDialog) {
            ExitAdDialog(onQuit = onBack, onContinue = chrome::closeExitDialog)
        }
    }
}

@Composable
private fun AutoHide(
    state: PlayerUiState,
    chrome: PlayerChrome,
) {
    val playback = state.playback
    val running = playback.isPlaying && !playback.isBuffering && !chrome.modalOpen
    LaunchedEffect(chrome.controlsVisible, chrome.interactions, running) {
        if (chrome.controlsVisible && running) {
            delay(CONTROLS_HIDE_DELAY_MS)
            chrome.hide()
        }
    }
}

@Composable
private fun VideoLayer(
    state: PlayerUiState,
    chrome: PlayerChrome,
    video: @Composable () -> Unit,
    rootFocus: FocusRequester,
    onAction: (PlayerAction) -> Unit,
) {
    val ready = state.phase == PlayerPhase.Ready
    val focus = remember { ControlFocus() }
    val controlsShown = ready && chrome.controlsVisible
    val hasUpNext = ready && state.upNext != null
    // While the picker or the dialog is open, nothing underneath can take focus.
    Box(Modifier.fillMaxSize().focusProperties { canFocus = !chrome.modalOpen }) {
        video()
        if (!ready) LoadingOverlay(state.info)
        if (ready && state.playback.isBuffering) BufferingLabel()
        if (controlsShown) {
            ControlsOverlay(
                state = state,
                focus = focus,
                seekEnabled = !state.timeline.inAd,
                onAction = onAction,
                onOpenPicker = chrome::openPicker,
            )
        }
        val upNext = state.upNext
        if (ready && upNext != null) {
            UpNextCard(
                upNext = upNext,
                bottomInset = if (controlsShown) UpNextAboveControls else TvSafeArea.vertical,
                watchFocus = focus.upNextPlay,
                onAction = onAction,
                onFocusChange = { chrome.upNextFocused = it },
            )
        }
    }
    FocusEffects(chrome, focus, rootFocus, controlsShown, hasUpNext, state.phase)
}

/** Keeps focus somewhere sensible as the controls come and go. */
@Composable
private fun FocusEffects(
    chrome: PlayerChrome,
    focus: ControlFocus,
    rootFocus: FocusRequester,
    controlsShown: Boolean,
    hasUpNext: Boolean,
    phase: PlayerPhase,
) {
    LaunchedEffect(controlsShown, chrome.showRequests, phase) {
        when {
            phase is PlayerPhase.Failed || chrome.modalOpen -> Unit
            controlsShown -> {
                val target = if (chrome.focusTarget == FocusTarget.SeekBar) focus.seekBar else focus.playPause
                if (!runCatching { target.requestFocus() }.getOrDefault(false)) focus.playPause.requestFocus()
            }
            !hasUpNext -> rootFocus.requestFocus()
        }
    }
    LaunchedEffect(hasUpNext) {
        if (hasUpNext && !chrome.modalOpen) focus.upNextPlay.requestFocus()
    }
    var wasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(chrome.pickerOpen) {
        if (wasOpen && !chrome.pickerOpen && controlsShown) focus.tracks.requestFocus()
        wasOpen = chrome.pickerOpen
    }
}

@Composable
private fun LoadingOverlay(
    info: PlayerInfo,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().background(Color.Black).testTag(PlayerTestTags.LOADING),
        verticalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        info.title?.let {
            Text(it, style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
        }
        Text(
            stringResource(R.string.player_loading),
            style = MaterialTheme.typography.titleLarge,
            color = TeleQcPalette.OnSurfaceVariant,
        )
    }
}

@Composable
private fun BufferingLabel(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            stringResource(R.string.player_buffering),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            modifier =
                Modifier
                    .background(TeleQcPalette.Scrim, MaterialTheme.shapes.medium)
                    .padding(horizontal = Spacing.l, vertical = Spacing.s)
                    .testTag(PlayerTestTags.BUFFERING),
        )
    }
}

@Composable
internal fun PlayerError(
    failure: PlayerFailure,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
) {
    val retry = remember { FocusRequester() }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(horizontal = TvSafeArea.horizontal, vertical = TvSafeArea.vertical),
        verticalArrangement = Arrangement.spacedBy(Spacing.l, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        title?.let {
            Text(
                it,
                style = MaterialTheme.typography.titleLarge,
                color = TeleQcPalette.OnSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            text = failure.message(),
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = ErrorWidth).testTag(PlayerTestTags.ERROR),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
            ControlButton(
                label = stringResource(R.string.player_retry),
                icon = null,
                onClick = onRetry,
                modifier = Modifier.focusRequester(retry),
            )
            ControlButton(label = stringResource(R.string.player_back), icon = null, onClick = onBack)
        }
    }
    LaunchedEffect(failure) { retry.requestFocus() }
}

private val ErrorWidth: Dp = 720.dp

@Composable
@ReadOnlyComposable
internal fun PlayerFailure.message(): String =
    when (this) {
        PlayerFailure.GeoBlocked -> stringResource(R.string.player_error_geo)
        PlayerFailure.NotFound -> stringResource(R.string.player_error_not_found)
        PlayerFailure.NotAvailable -> stringResource(R.string.player_error_not_available)
        PlayerFailure.NoPlayableSource -> stringResource(R.string.player_error_no_source)
        PlayerFailure.Network -> stringResource(R.string.player_error_network)
        PlayerFailure.Drm -> stringResource(R.string.player_error_drm)
        is PlayerFailure.Other -> stringResource(R.string.player_error_other, code)
    }

object PlayerTestTags {
    const val VIDEO = "player_video"
    const val ERROR = "player_error"
    const val LOADING = "player_loading"
    const val BUFFERING = "player_buffering"
    const val CONTROLS = "player_controls"
    const val SEEK_BAR = "player_seek_bar"
    const val SCRUB_BUBBLE = "player_scrub_bubble"
    const val PLAY_PAUSE = "player_play_pause"
    const val REWIND = "player_rewind"
    const val FORWARD = "player_forward"
    const val TRACKS = "player_tracks"
    const val NEXT_EPISODE = "player_next_episode"
    const val LIVE_BADGE = "player_live_badge"
    const val AD_LABEL = "player_ad_label"
    const val PICKER = "player_picker"
    const val SUBTITLES_OFF = "player_subtitles_off"
    const val UP_NEXT = "player_up_next"
    const val UP_NEXT_PLAY = "player_up_next_play"
    const val UP_NEXT_DISMISS = "player_up_next_dismiss"
    const val UP_NEXT_COUNTDOWN = "player_up_next_countdown"
    const val EXIT_DIALOG = "player_exit_dialog"
    const val EXIT_CONFIRM = "player_exit_confirm"
    const val EXIT_CONTINUE = "player_exit_continue"

    fun subtitle(id: String) = "player_subtitle_$id"

    fun audio(id: String) = "player_audio_$id"

    fun quality(cap: ca.betterteleqc.tv.core.model.QualityCap) = "player_quality_${cap.name}"
}
