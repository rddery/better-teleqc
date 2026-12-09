package ca.betterteleqc.tv.feature.player

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/** Where focus goes when the controls appear. */
internal enum class FocusTarget { PlayPause, SeekBar }

/** What is on screen over the video, and the clock for hiding the controls. */
@Stable
internal class PlayerChrome {
    var controlsVisible by mutableStateOf(true)
        private set
    var pickerOpen by mutableStateOf(false)
        private set
    var exitDialog by mutableStateOf(false)
        private set
    var upNextFocused by mutableStateOf(false)

    /** Counts key presses: restarts the auto-hide timer. */
    var interactions by mutableIntStateOf(0)
        private set

    /** Counts requests to show the controls: moves focus into them even when they were already visible. */
    var showRequests by mutableIntStateOf(0)
        private set
    var focusTarget by mutableStateOf(FocusTarget.PlayPause)
        private set

    val modalOpen get() = pickerOpen || exitDialog

    fun poke() {
        interactions++
    }

    fun show(target: FocusTarget = FocusTarget.PlayPause) {
        controlsVisible = true
        focusTarget = target
        showRequests++
        poke()
    }

    fun hide() {
        controlsVisible = false
    }

    fun openPicker() {
        controlsVisible = true
        pickerOpen = true
    }

    fun closePicker() {
        pickerOpen = false
        poke()
    }

    fun openExitDialog() {
        exitDialog = true
    }

    fun closeExitDialog() {
        exitDialog = false
    }
}

private val SelectKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/**
 * The remote at the root, ahead of whatever has focus. Returns true when the event is consumed.
 * Media keys and Menu work at any time; with the controls hidden, OK/Up/Down show them (no toggle) and
 * Left/Right seek ±10 s and show them. With the controls shown, other keys only restart the auto-hide timer.
 */
internal fun handlePlayerKey(
    event: KeyEvent,
    state: PlayerUiState,
    chrome: PlayerChrome,
    onAction: (PlayerAction) -> Unit,
): Boolean {
    val ready = state.phase == PlayerPhase.Ready
    if (!ready || (event.type != KeyEventType.KeyDown && event.type != KeyEventType.KeyUp)) return false
    val down = event.type == KeyEventType.KeyDown
    val canSeek = !state.timeline.inAd && !state.info.isLive
    return when {
        event.isMediaKey() || event.key == Key.Menu -> {
            if (down) mediaKeyDown(event, canSeek, chrome, onAction)
            true
        }
        chrome.modalOpen -> false
        chrome.controlsVisible -> {
            if (down) chrome.poke()
            false
        }
        else -> hiddenKey(event, down, canSeek, chrome, onAction)
    }
}

private fun KeyEvent.isMediaKey() = mediaAction(canSeek = true) != null

private fun mediaKeyDown(
    event: KeyEvent,
    canSeek: Boolean,
    chrome: PlayerChrome,
    onAction: (PlayerAction) -> Unit,
) {
    if (chrome.modalOpen) {
        // The picker or the dialog is up: play/pause and seeking still work, nothing else changes.
        (event.mediaAction(canSeek) as? Send)?.let { onAction(it.action) }
        return
    }
    if (event.key == Key.Menu) {
        chrome.openPicker()
        return
    }
    val result = event.mediaAction(canSeek)
    if (result !is Ignored) chrome.show(FocusTarget.PlayPause)
    (result as? Send)?.let { onAction(it.action) }
}

private fun hiddenKey(
    event: KeyEvent,
    down: Boolean,
    canSeek: Boolean,
    chrome: PlayerChrome,
    onAction: (PlayerAction) -> Unit,
): Boolean {
    val key = event.key
    val cardHasFocus = chrome.upNextFocused
    return when {
        key == Key.DirectionUp || key == Key.DirectionDown || (key in SelectKeys && !cardHasFocus) -> {
            if (down) chrome.show(FocusTarget.PlayPause)
            true
        }
        (key == Key.DirectionLeft || key == Key.DirectionRight) && !cardHasFocus -> {
            if (down && event.nativeKeyEvent.repeatCount == 0) {
                seekWhileHidden(if (key == Key.DirectionLeft) -1 else 1, canSeek, chrome, onAction)
            }
            true
        }
        else -> false
    }
}

private fun seekWhileHidden(
    direction: Int,
    canSeek: Boolean,
    chrome: PlayerChrome,
    onAction: (PlayerAction) -> Unit,
) {
    if (canSeek) onAction(PlayerAction.SeekBy(direction * SEEK_STEP_MS))
    chrome.show(if (canSeek) FocusTarget.SeekBar else FocusTarget.PlayPause)
}

private sealed interface MediaKeyResult

private class Send(
    val action: PlayerAction,
) : MediaKeyResult

/** A media key that does nothing here (seeking in an ad or on live). */
private object Ignored : MediaKeyResult

private fun KeyEvent.mediaAction(canSeek: Boolean): MediaKeyResult? =
    when (key) {
        Key.MediaPlayPause -> Send(PlayerAction.PlayPause)
        Key.MediaPlay -> Send(PlayerAction.Play)
        Key.MediaPause -> Send(PlayerAction.Pause)
        Key.MediaRewind -> if (canSeek) Send(PlayerAction.SeekBy(-SEEK_STEP_MS)) else Ignored
        Key.MediaFastForward -> if (canSeek) Send(PlayerAction.SeekBy(SEEK_STEP_MS)) else Ignored
        else -> null
    }
