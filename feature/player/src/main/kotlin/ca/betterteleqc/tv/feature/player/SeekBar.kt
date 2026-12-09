package ca.betterteleqc.tv.feature.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.FocusStyle
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TeleQcPalette

/** Seek step of a tap on Left/Right and of the media rewind and fast-forward keys. */
internal const val SEEK_STEP_MS = 10_000L

private const val SCRUB_FAST_AFTER_MS = 1_500L
private const val SCRUB_TURBO_AFTER_MS = 3_000L
private const val SCRUB_FAST_STEP_MS = 30_000L
private const val SCRUB_TURBO_STEP_MS = 60_000L

/** Minimum time between two scrub steps, so a remote repeating 30 times a second does not fly. */
private const val SCRUB_INTERVAL_MS = 250L

/**
 * Turns the key events of a held Left/Right into a seek: a tap is one [PlayerAction.SeekBy] of 10 s; a hold
 * moves a local preview [target] (10 s, then 30 s after 1.5 s, then 60 s after 3 s) and one [PlayerAction.SeekTo]
 * is sent on release.
 */
@Stable
internal class SeekTracker {
    /** The previewed position while scrubbing; null otherwise. */
    var target: Long? by mutableStateOf(null)
        private set

    private var pendingDirection = 0
    private var lastStepAt = 0L

    fun onDown(
        direction: Int,
        repeatCount: Int,
        heldMs: Long,
        eventTime: Long,
        positionMs: Long,
        durationMs: Long,
    ) {
        if (repeatCount == 0) {
            pendingDirection = direction
            return
        }
        val current = target
        if (current == null) {
            target = positionMs
            lastStepAt = eventTime - SCRUB_INTERVAL_MS
        }
        if (eventTime - lastStepAt >= SCRUB_INTERVAL_MS) {
            lastStepAt = eventTime
            target = ((target ?: positionMs) + direction * stepFor(heldMs)).coerceIn(0L, durationMs.coerceAtLeast(0L))
        }
    }

    /** The action to send when the key is released, if any. */
    fun onUp(direction: Int): PlayerAction? {
        val scrubbed = target
        val tapped = pendingDirection
        target = null
        pendingDirection = 0
        return when {
            scrubbed != null -> PlayerAction.SeekTo(scrubbed)
            tapped != 0 -> PlayerAction.SeekBy(direction * SEEK_STEP_MS)
            else -> null
        }
    }

    private fun stepFor(heldMs: Long): Long =
        when {
            heldMs < SCRUB_FAST_AFTER_MS -> SEEK_STEP_MS
            heldMs < SCRUB_TURBO_AFTER_MS -> SCRUB_FAST_STEP_MS
            else -> SCRUB_TURBO_STEP_MS
        }
}

private val BarHeight = 6.dp
private val ThumbSize = 20.dp
private val BubbleWidth = 80.dp
private val BubbleLift = 30.dp
private val AdMarkWidth = 4.dp
private val AdMarkColor = Color(0xFFFFC857)

/**
 * The VOD progress bar: played, buffered and ad-break marks, time labels, and (when [enabled]) a focusable bar
 * that seeks with Left/Right and scrubs while a key is held. Disabled during ads: shown, but not focusable.
 */
@Composable
internal fun SeekBar(
    playback: PlaybackStatus,
    adBreaks: List<AdBreakMark>,
    enabled: Boolean,
    onAction: (PlayerAction) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val tracker = remember { SeekTracker() }
    var focused by remember { mutableStateOf(false) }
    val scrubTarget = tracker.target
    val shownMs = scrubTarget ?: playback.positionMs
    val label = stringResource(R.string.player_seek_bar)
    Column(modifier) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(ThumbSize + Spacing.l)
                .then(
                    if (enabled) {
                        Modifier
                            .onPreviewKeyEvent { seekKey(it, tracker, playback, onAction) }
                            .onFocusChanged { focused = it.isFocused }
                            .focusRequester(focusRequester)
                            .focusable()
                    } else {
                        Modifier
                    },
                ).border(
                    BorderStroke(FocusStyle.borderWidth, if (focused) TeleQcPalette.Focus else Color.Transparent),
                    RoundedCornerShape(Spacing.s),
                ).testTag(PlayerTestTags.SEEK_BAR)
                .semantics { contentDescription = label },
        ) {
            BarTrack(playback, adBreaks, shownMs, focused || scrubTarget != null, maxWidth)
            if (scrubTarget != null) ScrubBubble(shownMs, fraction(shownMs, playback.durationMs), maxWidth)
        }
        SeekTimes(shownMs, playback.durationMs)
    }
}

@Composable
private fun BarTrack(
    playback: PlaybackStatus,
    adBreaks: List<AdBreakMark>,
    shownMs: Long,
    showThumb: Boolean,
    width: Dp,
) {
    val duration = playback.durationMs
    val played = fraction(shownMs, duration)
    Box(Modifier.fillMaxWidth().fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
        Box(
            Modifier
                .padding(horizontal = Spacing.s)
                .fillMaxWidth()
                .height(BarHeight)
                .background(Color.White.copy(alpha = TRACK_ALPHA), CircleShape),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction(playback.bufferedMs, duration))
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = BUFFER_ALPHA), CircleShape),
            )
            Box(
                Modifier
                    .fillMaxWidth(played)
                    .fillMaxHeight()
                    .background(TeleQcPalette.Accent, CircleShape),
            )
            val inner = width - Spacing.l
            adBreaks.forEach { mark ->
                Box(
                    Modifier
                        .offset(x = inner * fraction(mark.startMs, duration))
                        .width(AdMarkWidth)
                        .fillMaxHeight()
                        .background(AdMarkColor),
                )
            }
        }
        if (showThumb) {
            Box(
                Modifier
                    .offset(x = Spacing.s + (width - Spacing.l) * played - ThumbSize / 2)
                    .size(ThumbSize)
                    .background(TeleQcPalette.Focus, CircleShape),
            )
        }
    }
}

@Composable
private fun ScrubBubble(
    positionMs: Long,
    fraction: Float,
    width: Dp,
) {
    val centre = Spacing.s + (width - Spacing.l) * fraction
    val x = (centre - BubbleWidth / 2).coerceIn(0.dp, width - BubbleWidth)
    Text(
        text = formatClock(positionMs),
        style = MaterialTheme.typography.labelLarge,
        color = TeleQcPalette.OnAccent,
        modifier =
            Modifier
                .offset(x = x, y = -BubbleLift)
                .width(BubbleWidth)
                .background(TeleQcPalette.Accent, RoundedCornerShape(Spacing.s))
                .padding(vertical = Spacing.xs)
                .testTag(PlayerTestTags.SCRUB_BUBBLE),
        textAlign = TextAlign.Center,
    )
}

private const val TRACK_ALPHA = 0.25f
private const val BUFFER_ALPHA = 0.4f

private fun fraction(
    valueMs: Long,
    durationMs: Long,
): Float = if (durationMs <= 0) 0f else (valueMs.toFloat() / durationMs).coerceIn(0f, 1f)

private fun seekKey(
    event: KeyEvent,
    tracker: SeekTracker,
    playback: PlaybackStatus,
    onAction: (PlayerAction) -> Unit,
): Boolean {
    val direction =
        when (event.key) {
            Key.DirectionLeft -> -1
            Key.DirectionRight -> 1
            else -> return false
        }
    when (event.type) {
        KeyEventType.KeyDown -> {
            val native = event.nativeKeyEvent
            tracker.onDown(
                direction = direction,
                repeatCount = native.repeatCount,
                heldMs = native.eventTime - native.downTime,
                eventTime = native.eventTime,
                positionMs = playback.positionMs,
                durationMs = playback.durationMs,
            )
        }
        KeyEventType.KeyUp -> tracker.onUp(direction)?.let(onAction)
        else -> Unit
    }
    return true
}

/** `M:SS`, or `H:MM:SS` from one hour. */
internal fun formatClock(ms: Long): String {
    val total = ms.coerceAtLeast(0L) / MILLIS_PER_SECOND
    val hours = total / SECONDS_PER_HOUR
    val minutes = total % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val seconds = total % SECONDS_PER_MINUTE
    val ss = seconds.toString().padStart(2, '0')
    return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$ss" else "$minutes:$ss"
}

/** Elapsed (or scrub target) on the left, total on the right, under the bar. */
@Composable
private fun SeekTimes(
    positionMs: Long,
    durationMs: Long,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.s), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatClock(positionMs), style = MaterialTheme.typography.labelLarge, color = TeleQcPalette.OnSurface)
        Text(
            formatClock(durationMs),
            style = MaterialTheme.typography.labelLarge,
            color = TeleQcPalette.OnSurfaceVariant,
        )
    }
}

private const val MILLIS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L
