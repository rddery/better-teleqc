package ca.betterteleqc.tv.feature.player

import ca.betterteleqc.tv.core.model.Playable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

internal const val UP_NEXT_COUNTDOWN_SECONDS = 10

/**
 * The up next card of one player screen: whether it shows, and the autoplay countdown. [onChange] is called
 * after each countdown tick (the ViewModel re-renders), [onAutoplay] when it reaches 0.
 */
internal class UpNextController(
    private val scope: CoroutineScope,
    private val onChange: () -> Unit,
    private val onAutoplay: () -> Unit,
) {
    /** The episode to chain; null while unknown and when there is none. */
    var next: Playable? = null

    /** Autoplay setting read when the player started. */
    var autoplay: Boolean = true

    /** True once the user pressed "Annuler": no card and no autoplay for this episode. */
    var dismissed: Boolean = false
        private set

    private var visible = false
    private var countdown: Int? = null
    private var job: Job? = null

    /** Shows or hides the card as [shouldShow] changes; the countdown starts when it appears. */
    fun update(shouldShow: Boolean) {
        val show = shouldShow && next != null && !dismissed
        if (show && !visible) {
            visible = true
            if (autoplay) startCountdown()
        } else if (!show && visible) {
            hide()
        }
    }

    fun dismiss() {
        dismissed = true
        hide()
    }

    /** Hides the card and stops the countdown without dismissing it (the player stopped or the user seeked back). */
    fun hide() {
        visible = false
        countdown = null
        job?.cancel()
        job = null
    }

    fun toUi(): UpNext? = next?.takeIf { visible }?.let { UpNext(it.title, it.subtitle, it.imageUrl, countdown) }

    private fun startCountdown() {
        countdown = UP_NEXT_COUNTDOWN_SECONDS
        job =
            scope.launch {
                while ((countdown ?: 0) > 0) {
                    delay(1.seconds)
                    countdown = countdown?.minus(1)
                    onChange()
                }
                onAutoplay()
            }
    }
}
