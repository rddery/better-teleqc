package ca.betterteleqc.tv.feature.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.navigation.toRoute
import ca.betterteleqc.tv.core.data.catalog.CatalogRepository
import ca.betterteleqc.tv.core.data.di.ApplicationScope
import ca.betterteleqc.tv.core.data.personal.PlaybackPreferencesRepository
import ca.betterteleqc.tv.core.data.personal.ProgressRepository
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import ca.betterteleqc.tv.core.player.PlaybackResolver
import ca.betterteleqc.tv.core.player.PlaybackResult
import ca.betterteleqc.tv.core.player.PlaybackSource
import ca.betterteleqc.tv.core.player.brightcove.AdBreak
import ca.betterteleqc.tv.feature.player.engine.EngineError
import ca.betterteleqc.tv.feature.player.engine.EngineState
import ca.betterteleqc.tv.feature.player.engine.EngineTrack
import ca.betterteleqc.tv.feature.player.engine.PlaybackEngine
import ca.betterteleqc.tv.feature.player.engine.PlaybackEngineFactory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** One-shot instructions for the screen. */
sealed interface PlayerEvent {
    /** Playback is over (no next episode, or autoplay is off): leave the player. */
    data object Close : PlayerEvent

    /** Replace this player with [route], the next episode. */
    data class PlayNext(
        val route: PlayerRoute,
    ) : PlayerEvent
}

/**
 * Resolves the stream, then drives a [PlaybackEngine]: resume and progress saving, ad breaks, the up next card,
 * track choices and their saved defaults. The engine is released when the screen stops (Fire TV has few
 * decoders; Amazon asks apps to free them in the background) and recreated at the same position on start.
 */
@Suppress("TooManyFunctions") // One state machine (resolve, engine, ticker, up next) over shared mutable state.
@HiltViewModel
class PlayerViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val resolver: PlaybackResolver,
        private val engineFactory: PlaybackEngineFactory,
        progressRepository: ProgressRepository,
        catalogRepository: CatalogRepository,
        private val preferencesRepository: PlaybackPreferencesRepository,
        clock: Clock,
        @param:ApplicationScope private val appScope: CoroutineScope,
    ) : ViewModel() {
        private val route = savedStateHandle.toRoute<PlayerRoute>()
        private val recorder = ProgressRecorder(route, progressRepository, clock, appScope)
        private val nextFinder = NextEpisodeFinder(catalogRepository)
        private val upNext = UpNextController(viewModelScope, ::render, ::playNextNow)

        private val _state = MutableStateFlow(PlayerUiState(info = route.toInfo()))
        val state: StateFlow<PlayerUiState> = _state.asStateFlow()
        private val _player = MutableStateFlow<Player?>(null)

        /** The Media3 player to attach a video view to; null while stopped or resolving. */
        val player: StateFlow<Player?> = _player.asStateFlow()
        private val eventChannel = Channel<PlayerEvent>(Channel.BUFFERED)
        val events: Flow<PlayerEvent> = eventChannel.receiveAsFlow()

        private var source: PlaybackSource? = null
        private var phase: PlayerPhase = PlayerPhase.Loading
        private var engine: PlaybackEngine? = null
        private var engineState = EngineState()
        private var quality = QualityCap.Auto
        private var heldPositionMs: Long? = null
        private var started = false
        private var nextRequested = false
        private var done = false
        private var startJob: Job? = null
        private var engineJob: Job? = null
        private var tickerJob: Job? = null

        init {
            resolve()
        }

        fun onStart() {
            started = true
            if (source != null && engine == null && phase !is PlayerPhase.Failed) startEngine()
        }

        fun onStop() {
            started = false
            startJob?.cancel()
            engine?.let {
                saveProgress()
                heldPositionMs =
                    it.state.value
                        .takeIf { s -> !s.isEnded }
                        ?.positionMs
            }
            releaseEngine()
            render()
        }

        fun onAction(action: PlayerAction) {
            val engine = engine
            when (action) {
                PlayerAction.PlayPause ->
                    if (engine?.state?.value?.playWhenReady ==
                        true
                    ) {
                        engine.pause()
                    } else {
                        engine?.play()
                    }
                PlayerAction.Play -> engine?.play()
                PlayerAction.Pause -> engine?.pause()
                is PlayerAction.SeekBy -> seekTo(currentState().positionMs + action.deltaMs)
                is PlayerAction.SeekTo -> seekTo(action.positionMs)
                is PlayerAction.SelectSubtitles -> selectSubtitles(action.id)
                is PlayerAction.SelectAudio -> selectAudio(action.id)
                is PlayerAction.SelectQuality -> selectQuality(action.cap)
                PlayerAction.PlayNextNow -> playNextNow()
                PlayerAction.DismissUpNext -> {
                    upNext.dismiss()
                    render()
                }
                PlayerAction.Retry -> retry()
            }
        }

        override fun onCleared() {
            if (engine != null) saveProgress()
            releaseEngine()
        }

        private fun resolve() {
            phase = PlayerPhase.Loading
            render()
            viewModelScope.launch {
                when (val result = resolver.resolve(route.toRequest())) {
                    is PlaybackResult.Success -> {
                        source = result.source
                        if (started) startEngine()
                    }
                    is PlaybackResult.Failure -> {
                        phase = PlayerPhase.Failed(result.error.toFailure())
                        render()
                    }
                }
            }
        }

        private fun retry() {
            if (phase !is PlayerPhase.Failed) return
            releaseEngine()
            if (source == null) {
                resolve()
            } else {
                phase = PlayerPhase.Loading
                render()
                if (started) startEngine()
            }
        }

        private fun startEngine() {
            val playable = source ?: return
            startJob?.cancel()
            startJob =
                viewModelScope.launch {
                    val preferences = preferencesRepository.preferences.first()
                    val start = heldPositionMs ?: recorder.resumePositionMs()
                    heldPositionMs = null
                    quality = preferences.quality
                    upNext.autoplay = preferences.autoplayNext
                    val created = engineFactory.create()
                    engine = created
                    _player.value = created.player
                    created.prepare(playable, start, preferences)
                    engineJob = launch { created.state.collect(::onEngineState) }
                    phase = PlayerPhase.Ready
                    render()
                    resolveNextEpisode()
                }
        }

        private fun resolveNextEpisode() {
            if (nextRequested || route.isLive) return
            nextRequested = true
            viewModelScope.launch {
                upNext.next = nextFinder.find(route)
                onEngineState(currentState())
            }
        }

        private fun releaseEngine() {
            tickerJob?.cancel()
            engineJob?.cancel()
            upNext.hide()
            engine?.release()
            engine = null
            engineState = EngineState()
            _player.value = null
        }

        private fun onEngineState(state: EngineState) {
            val before = engineState
            engineState = state
            if (before.playWhenReady != state.playWhenReady) {
                if (!state.playWhenReady && !state.isEnded) saveProgress()
                updateTicker(state.playWhenReady)
            }
            val error = state.error
            when {
                error != null -> onError(error)
                state.isEnded && !done -> onEnded()
                else -> {
                    upNext.update(shouldShowUpNext(state))
                    render()
                }
            }
        }

        private fun updateTicker(playing: Boolean) {
            tickerJob?.cancel()
            if (!playing) return
            tickerJob =
                viewModelScope.launch {
                    launch {
                        while (true) {
                            delay(POSITION_POLL)
                            engine?.refreshPosition()
                        }
                    }
                    while (true) {
                        delay(SAVE_INTERVAL)
                        saveProgress()
                    }
                }
        }

        private fun onError(error: EngineError) {
            if (route.isLive && error.isBehindLiveWindow) {
                // Fell out of the 30 s live window (e.g. after a long pause): jump back to the live edge.
                engine?.rejoinLive()
                return
            }
            heldPositionMs =
                engine
                    ?.state
                    ?.value
                    ?.positionMs
                    ?.takeIf { !route.isLive }
            releaseEngine()
            phase = PlayerPhase.Failed(error.failure)
            render()
        }

        private fun onEnded() {
            done = true
            upNext.hide()
            effectiveDuration(engineState).let { recorder.save(it, it) }
            val next = upNext.next
            if (next != null && upNext.autoplay && !upNext.dismissed) {
                eventChannel.trySend(PlayerEvent.PlayNext(PlayerRoute.of(next)))
            } else {
                eventChannel.trySend(PlayerEvent.Close)
            }
            render()
        }

        private fun playNextNow() {
            val next = upNext.next ?: return
            if (done) return
            done = true
            upNext.hide()
            saveProgress()
            eventChannel.trySend(PlayerEvent.PlayNext(PlayerRoute.of(next)))
            render()
        }

        private fun seekTo(targetMs: Long) {
            val engine = engine ?: return
            val state = engine.state.value
            if (route.isLive || isInAd(state.positionMs)) return
            val duration = effectiveDuration(state)
            engine.seekTo(if (duration > 0) targetMs.coerceIn(0, duration) else targetMs.coerceAtLeast(0))
        }

        private fun selectSubtitles(id: String?) {
            val engine = engine ?: return
            val language =
                engine.state.value.textTracks
                    .firstOrNull { it.id == id }
                    ?.language
                    ?.substringBefore('-')
            engine.selectText(id)
            updatePreferences {
                it.copy(
                    subtitlesEnabled = id != null,
                    language =
                        if (id != null &&
                            language != null
                        ) {
                            language
                        } else {
                            it.language
                        },
                )
            }
        }

        private fun selectAudio(id: String) {
            val engine = engine ?: return
            val described =
                engine.state.value.audioTracks
                    .firstOrNull { it.id == id }
                    ?.isDescribed == true
            engine.selectAudio(id)
            updatePreferences { it.copy(describedVideo = described) }
        }

        private fun selectQuality(cap: QualityCap) {
            engine?.setQualityCap(cap)
            quality = cap
            updatePreferences { it.copy(quality = cap) }
            render()
        }

        private fun updatePreferences(transform: (PlaybackPreferences) -> PlaybackPreferences) {
            appScope.launch { preferencesRepository.update(transform) }
        }

        private fun saveProgress() {
            val state = currentState()
            recorder.save(state.positionMs, effectiveDuration(state))
        }

        /** The engine's live snapshot (its position is fresh even between events); the last one when stopped. */
        private fun currentState(): EngineState {
            val engine = engine ?: return engineState
            engine.refreshPosition()
            return engine.state.value
        }

        private fun effectiveDuration(state: EngineState): Long =
            if (route.isLive) 0 else state.durationMs.takeIf { it > 0 } ?: source?.durationMs ?: 0

        private fun isInAd(positionMs: Long) = source?.adBreaks.orEmpty().any { positionMs in it.range() }

        private fun playNextAtMs(durationMs: Long): Long? =
            upNext.next?.let { route.playNextAtMs ?: durationMs.takeIf { it > 0 }?.minus(UP_NEXT_BEFORE_END_MS) }

        private fun shouldShowUpNext(state: EngineState): Boolean =
            playNextAtMs(effectiveDuration(state))?.let { state.positionMs >= it } == true

        private fun render() {
            val state = engineState
            val live = engine != null
            val duration = effectiveDuration(state)
            _state.value =
                PlayerUiState(
                    phase = phase,
                    info = route.toInfo(),
                    playback =
                        PlaybackStatus(
                            isPlaying = state.playWhenReady,
                            isBuffering = live && state.isBuffering,
                            positionMs = state.positionMs,
                            durationMs = duration,
                            bufferedMs = state.bufferedMs,
                            isEnded = state.isEnded,
                        ),
                    timeline =
                        Timeline(
                            adBreaks = source?.adBreaks.orEmpty().map { AdBreakMark(it.startMs, it.durationMs) },
                            playNextAtMs = playNextAtMs(duration),
                            inAd = isInAd(state.positionMs),
                        ),
                    tracks = trackMenu(state, quality),
                    upNext = upNext.toUi(),
                )
        }

        private companion object {
            const val POSITION_POLL = 500L
            val SAVE_INTERVAL = 10.seconds
            val UP_NEXT_BEFORE_END_MS = 30.seconds.inWholeMilliseconds
        }
    }

private fun PlayerRoute.toInfo() = PlayerInfo(title = title, subtitle = subtitle, isLive = isLive)

private fun AdBreak.range() = startMs until startMs + durationMs

private fun trackMenu(
    state: EngineState,
    quality: QualityCap,
) = TrackMenu(
    subtitles = state.textTracks.map { it.toOption() },
    audio = if (state.audioTracks.size > 1) state.audioTracks.map { it.toOption() } else emptyList(),
    quality = quality,
)

private fun EngineTrack.toOption() = TrackOption(id, label, language, selected, isAccessibility)
