package ca.betterteleqc.tv.feature.player

import androidx.compose.ui.focus.FocusRequester

/** Focus handles the root needs to move focus into the controls. */
internal class ControlFocus(
    val playPause: FocusRequester = FocusRequester(),
    val seekBar: FocusRequester = FocusRequester(),
    val tracks: FocusRequester = FocusRequester(),
    val upNextPlay: FocusRequester = FocusRequester(),
)
