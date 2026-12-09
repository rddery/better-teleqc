package ca.betterteleqc.tv.feature.player.engine

import androidx.media3.common.Player
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import ca.betterteleqc.tv.core.player.PlaybackSource
import ca.betterteleqc.tv.feature.player.PlayerFailure
import kotlinx.coroutines.flow.StateFlow

/**
 * The seam between the ViewModel and the media player, so the ViewModel is tested on the JVM with a fake.
 * Commands are fire-and-forget; everything observable is in [state]. One engine = one prepared source; release
 * it and create another (see [PlaybackEngineFactory]) to start over.
 */
interface PlaybackEngine {
    /** The Media3 player to attach a view to; null for engines without a surface (tests). */
    val player: Player?

    val state: StateFlow<EngineState>

    /** Loads [source], applies [preferences] (subtitles, described video, quality) and starts playing. */
    fun prepare(
        source: PlaybackSource,
        startPositionMs: Long?,
        preferences: PlaybackPreferences,
    )

    fun play()

    fun pause()

    fun seekTo(positionMs: Long)

    /** Jumps back to the live edge and reloads (after falling out of the live window). */
    fun rejoinLive()

    /** null turns subtitles off. */
    fun selectText(id: String?)

    fun selectAudio(id: String)

    fun setQualityCap(cap: QualityCap)

    /** Re-reads the position and buffered amount into [state] (the player sends no event while time passes). */
    fun refreshPosition()

    fun release()
}

fun interface PlaybackEngineFactory {
    fun create(): PlaybackEngine
}

/** A snapshot of the player. Times in milliseconds; [durationMs] is 0 while unknown and for live. */
data class EngineState(
    /** The intent to play: true while playing and while rebuffering, false once paused or ended. */
    val playWhenReady: Boolean = false,
    val isBuffering: Boolean = true,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedMs: Long = 0,
    val isEnded: Boolean = false,
    val error: EngineError? = null,
    val textTracks: List<EngineTrack> = emptyList(),
    val audioTracks: List<EngineTrack> = emptyList(),
)

data class EngineError(
    val failure: PlayerFailure,
    /** Live only: the position fell out of the DVR window; recover with [PlaybackEngine.rejoinLive]. */
    val isBehindLiveWindow: Boolean = false,
)

data class EngineTrack(
    /** Stable for the life of one engine; pass it back to `selectText` / `selectAudio`. */
    val id: String,
    /** Ready to show, in French. */
    val label: String,
    val language: String?,
    val selected: Boolean,
    /** Captions for the deaf and hard of hearing, or described video. */
    val isAccessibility: Boolean,
    val isDescribed: Boolean = false,
)
