package ca.betterteleqc.tv.core.designsystem

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.launch

/**
 * When something inside gains focus, scrolls this whole element into view (not only the focused child). Use it on
 * a card with its title, or on a block whose label sits outside its focusables.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.bringIntoViewOnFocus(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    return bringIntoViewRequester(requester).onFocusChanged { state ->
        if (state.hasFocus) scope.launch { requester.bringIntoView() }
    }
}

/**
 * How every scrolling list scrolls to the focused element on TV: as little as possible, like the default, but
 * leaving [margin] pixels between it and the edge so the focus scale, the border and the next item stay visible
 * (the default stops with the element touching the edge, ignoring content padding).
 *
 * An element too large to fit with its margins gets what is left of them; one larger than the list is aligned on
 * its leading edge, where titles and headers sit.
 */
internal class MarginBringIntoViewSpec(
    private val margin: Float,
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float {
        if (size > containerSize) return offset
        val room = ((containerSize - size) / 2).coerceAtMost(margin)
        val leading = offset - room
        val trailing = offset + size + room - containerSize
        return when {
            leading < 0 -> leading
            trailing > 0 -> trailing
            else -> 0f
        }
    }
}
