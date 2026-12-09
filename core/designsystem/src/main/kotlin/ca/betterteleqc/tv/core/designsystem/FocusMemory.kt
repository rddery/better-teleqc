package ca.betterteleqc.tv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

/**
 * Remembers which item of a screen had focus, across recompositions and the back stack (it is saved with the
 * screen's `NavBackStackEntry`), so that coming back to a screen puts focus on the card that was opened.
 *
 * Tag each focusable with [focusMemory] and a key that is stable across reloads (rail id + tile id), then call
 * [RestoreFocus] once the content is on screen.
 */
@Stable
class FocusMemory internal constructor(
    initialKey: String?,
) {
    /** Key of the item that last had focus, or null if nothing on this screen was focused yet. */
    var focusedKey: String? by mutableStateOf(initialKey)
        private set

    private val requesters = HashMap<String, FocusRequester>()

    fun requester(key: String): FocusRequester = requesters.getOrPut(key) { FocusRequester() }

    internal fun onFocused(key: String) {
        focusedKey = key
    }

    /**
     * Moves focus to the remembered item, else to [fallbackKey]. Returns false if neither is on screen yet
     * (e.g. lazily composed and not laid out); the caller can retry next frame.
     */
    fun restore(fallbackKey: String? = null): Boolean =
        listOfNotNull(focusedKey, fallbackKey).distinct().any { key ->
            requesters[key]?.let { requester -> runCatching { requester.requestFocus() }.getOrDefault(false) } == true
        }

    companion object {
        internal val Saver: Saver<FocusMemory, String> =
            Saver(save = { it.focusedKey.orEmpty() }, restore = { FocusMemory(it.ifEmpty { null }) })
    }
}

@Composable
fun rememberFocusMemory(): FocusMemory = rememberSaveable(saver = FocusMemory.Saver) { FocusMemory(null) }

/**
 * Makes this item restorable by [memory] under [key]. It may be put on a focusable or on a container (a card
 * with its title): restoring focuses the first focusable inside.
 */
fun Modifier.focusMemory(
    memory: FocusMemory,
    key: String,
): Modifier =
    focusRequester(memory.requester(key))
        .onFocusChanged { if (it.hasFocus) memory.onFocused(key) }

/**
 * Once [ready] (content laid out), puts focus back where it was, else on [fallbackKey] (the screen's initial
 * focus). Retries for a few frames because lazy lists compose their items after the first layout pass.
 */
@Composable
fun RestoreFocus(
    memory: FocusMemory,
    ready: Boolean,
    fallbackKey: String?,
) {
    LaunchedEffect(memory, ready) {
        if (!ready) return@LaunchedEffect
        repeat(RESTORE_ATTEMPTS) {
            withFrameNanos { }
            if (memory.restore(fallbackKey)) return@LaunchedEffect
        }
    }
}

private const val RESTORE_ATTEMPTS = 5
