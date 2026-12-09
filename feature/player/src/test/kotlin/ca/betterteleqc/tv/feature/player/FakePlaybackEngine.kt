package ca.betterteleqc.tv.feature.player

import androidx.media3.common.Player
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import ca.betterteleqc.tv.core.player.PlaybackSource
import ca.betterteleqc.tv.feature.player.engine.EngineState
import ca.betterteleqc.tv.feature.player.engine.PlaybackEngine
import ca.betterteleqc.tv.feature.player.engine.PlaybackEngineFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** A scriptable [PlaybackEngine]: tests move time and tracks with [update]; commands are recorded. */
class FakePlaybackEngine : PlaybackEngine {
    override val player: Player? = null
    private val _state = MutableStateFlow(EngineState())
    override val state: StateFlow<EngineState> = _state

    var preparedSource: PlaybackSource? = null
    var startPositionMs: Long? = null
    var preferences: PlaybackPreferences? = null
    var released = false
    var rejoins = 0
    var appliedQuality: QualityCap? = null
    val seeks = mutableListOf<Long>()

    fun update(transform: EngineState.() -> EngineState) = _state.update { it.transform() }

    override fun prepare(
        source: PlaybackSource,
        startPositionMs: Long?,
        preferences: PlaybackPreferences,
    ) {
        preparedSource = source
        this.startPositionMs = startPositionMs
        this.preferences = preferences
        _state.update { it.copy(playWhenReady = true, isBuffering = true) }
    }

    override fun play() = update { copy(playWhenReady = true, isEnded = false) }

    override fun pause() = update { copy(playWhenReady = false) }

    override fun seekTo(positionMs: Long) {
        seeks += positionMs
        update { copy(positionMs = positionMs) }
    }

    override fun rejoinLive() {
        rejoins++
        update { copy(error = null) }
    }

    override fun selectText(id: String?) =
        update { copy(textTracks = textTracks.map { it.copy(selected = it.id == id) }) }

    override fun selectAudio(id: String) =
        update {
            copy(audioTracks = audioTracks.map { it.copy(selected = it.id == id) })
        }

    override fun setQualityCap(cap: QualityCap) {
        appliedQuality = cap
    }

    override fun refreshPosition() = Unit

    override fun release() {
        released = true
    }
}

/** Hands out [FakePlaybackEngine]s, keeping every one created. */
class FakePlaybackEngineFactory : PlaybackEngineFactory {
    val engines = mutableListOf<FakePlaybackEngine>()
    val current get() = engines.last()

    override fun create(): PlaybackEngine = FakePlaybackEngine().also { engines += it }
}
