package ca.betterteleqc.tv.feature.player.engine

import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import ca.betterteleqc.tv.core.player.PlaybackSource
import ca.betterteleqc.tv.core.player.PlayerFactory
import ca.betterteleqc.tv.core.player.toMediaItem
import ca.betterteleqc.tv.feature.player.toFailure
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** [PlaybackEngine] over an [ExoPlayer]. Thin on purpose: the logic lives in the ViewModel and [TrackMapping]. */
class ExoPlaybackEngine(
    override val player: ExoPlayer,
) : PlaybackEngine {
    private val _state = MutableStateFlow(EngineState())
    override val state: StateFlow<EngineState> = _state.asStateFlow()
    private var error: EngineError? = null
    private var isLive = false

    private val listener =
        object : Player.Listener {
            override fun onEvents(
                player: Player,
                events: Player.Events,
            ) = publish()

            override fun onPlayerError(error: PlaybackException) {
                this@ExoPlaybackEngine.error =
                    EngineError(
                        failure = error.toFailure(),
                        isBehindLiveWindow = error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW,
                    )
                publish()
            }
        }

    init {
        player.addListener(listener)
    }

    override fun prepare(
        source: PlaybackSource,
        startPositionMs: Long?,
        preferences: PlaybackPreferences,
    ) {
        isLive = source.isLive
        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .applyPreferences(preferences)
                .build()
        val item = source.toMediaItem()
        if (startPositionMs != null && !source.isLive) {
            player.setMediaItem(item, startPositionMs)
        } else {
            player.setMediaItem(item)
        }
        player.prepare()
        player.playWhenReady = true
        publish()
    }

    override fun play() {
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        player.play()
    }

    override fun pause() = player.pause()

    override fun seekTo(positionMs: Long) {
        player.seekTo(positionMs)
        publish()
    }

    override fun rejoinLive() {
        error = null
        player.seekToDefaultPosition()
        player.prepare()
        publish()
    }

    override fun selectText(id: String?) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (id == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val (group, index) = find(C.TRACK_TYPE_TEXT, id) ?: return
            builder
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
        }
        player.trackSelectionParameters = builder.build()
    }

    override fun selectAudio(id: String) {
        val (group, index) = find(C.TRACK_TYPE_AUDIO, id) ?: return
        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
                .build()
    }

    override fun setQualityCap(cap: QualityCap) {
        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .applyQuality(cap)
                .build()
    }

    override fun refreshPosition() = publish()

    override fun release() {
        player.removeListener(listener)
        player.release()
    }

    private fun find(
        type: Int,
        id: String,
    ): Pair<Tracks.Group, Int>? {
        val parts = id.split(ID_SEPARATOR)
        val group = parts.getOrNull(1)?.toIntOrNull()?.let { player.currentTracks.groups.getOrNull(it) }
        val index = parts.getOrNull(2)?.toIntOrNull() ?: -1
        val valid = parts.size == ID_PARTS && parts[0] == typeName(type) && group?.type == type
        return if (valid && index in 0 until group.length) group to index else null
    }

    private fun publish() {
        val playbackState = player.playbackState
        val ended = playbackState == Player.STATE_ENDED
        val dynamic = isLive || player.isCurrentMediaItemDynamic
        _state.value =
            EngineState(
                playWhenReady = player.playWhenReady && !ended,
                isBuffering = playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE,
                positionMs = player.currentPosition.coerceAtLeast(0),
                durationMs = if (dynamic) 0 else player.duration.takeIf { it != C.TIME_UNSET } ?: 0,
                bufferedMs = player.bufferedPosition.coerceAtLeast(0),
                isEnded = ended,
                error = error,
                textTracks = tracksOf(C.TRACK_TYPE_TEXT),
                audioTracks = tracksOf(C.TRACK_TYPE_AUDIO),
            )
    }

    private fun tracksOf(type: Int): List<EngineTrack> =
        buildList {
            player.currentTracks.groups.forEachIndexed { groupIndex, group ->
                if (group.type != type) return@forEachIndexed
                for (index in 0 until group.length) {
                    if (!group.isTrackSupported(index)) continue
                    val format = group.getTrackFormat(index)
                    val description =
                        if (type == C.TRACK_TYPE_TEXT) {
                            describeText(format.language, format.label, format.roleFlags)
                        } else {
                            describeAudio(format.language, format.label, format.roleFlags)
                        }
                    add(
                        EngineTrack(
                            id = "${typeName(type)}$ID_SEPARATOR$groupIndex$ID_SEPARATOR$index",
                            label = description.label,
                            language = format.language,
                            selected = group.isTrackSelected(index),
                            isAccessibility = description.isAccessibility,
                            isDescribed = description.isDescribed,
                        ),
                    )
                }
            }
        }

    private fun typeName(type: Int) = if (type == C.TRACK_TYPE_TEXT) "text" else "audio"

    private companion object {
        const val ID_SEPARATOR = ":"
        const val ID_PARTS = 3
    }
}

/** Builds an [ExoPlaybackEngine] around a fresh ExoPlayer from [PlayerFactory]. */
class ExoPlaybackEngineFactory
    @Inject
    constructor(
        private val playerFactory: PlayerFactory,
    ) : PlaybackEngineFactory {
        override fun create(): PlaybackEngine = ExoPlaybackEngine(playerFactory.create())
    }
