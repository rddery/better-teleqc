package ca.betterteleqc.tv.feature.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.navigation.toRoute
import ca.betterteleqc.tv.core.player.PlaybackError
import ca.betterteleqc.tv.core.player.PlaybackResolver
import ca.betterteleqc.tv.core.player.PlaybackResult
import ca.betterteleqc.tv.core.player.PlaybackSource
import ca.betterteleqc.tv.core.player.PlayerFactory
import ca.betterteleqc.tv.core.player.toMediaItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface PlayerUiState {
    data object Loading : PlayerUiState

    data object Playing : PlayerUiState

    data class Failed(
        val failure: PlayerFailure,
    ) : PlayerUiState
}

/** What went wrong, from the Playback API ([PlaybackError]) or from the player itself. */
sealed interface PlayerFailure {
    data object GeoBlocked : PlayerFailure

    data object NotFound : PlayerFailure

    data object NoPlayableSource : PlayerFailure

    data object Network : PlayerFailure

    data object Drm : PlayerFailure

    data class Other(
        val code: String,
    ) : PlayerFailure
}

/**
 * Resolves the stream, then owns the ExoPlayer. The player is released when the screen stops (Fire TV has
 * few decoders; Amazon asks apps to free them in the background) and recreated at the same position on start.
 */
@HiltViewModel
class PlayerViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val resolver: PlaybackResolver,
        private val playerFactory: PlayerFactory,
    ) : ViewModel() {
        private val route = savedStateHandle.toRoute<PlayerRoute>()
        private val _state = MutableStateFlow<PlayerUiState>(PlayerUiState.Loading)
        val state: StateFlow<PlayerUiState> = _state.asStateFlow()
        private val _player = MutableStateFlow<ExoPlayer?>(null)
        val player: StateFlow<ExoPlayer?> = _player.asStateFlow()

        private var source: PlaybackSource? = null
        private var resumePositionMs = C.TIME_UNSET
        private var started = false

        init {
            resolve()
        }

        fun retry() {
            releasePlayer(keepPosition = true)
            if (source == null) resolve() else startPlayer()
        }

        fun onStart() {
            started = true
            if (source != null && _player.value == null && _state.value !is PlayerUiState.Failed) startPlayer()
        }

        fun onStop() {
            started = false
            releasePlayer(keepPosition = true)
        }

        override fun onCleared() = releasePlayer(keepPosition = false)

        private fun resolve() {
            _state.value = PlayerUiState.Loading
            viewModelScope.launch {
                when (val result = resolver.resolve(route.toRequest())) {
                    is PlaybackResult.Success -> {
                        source = result.source
                        if (started) startPlayer()
                    }
                    is PlaybackResult.Failure -> _state.value = PlayerUiState.Failed(result.error.toFailure())
                }
            }
        }

        private fun startPlayer() {
            val playable = source ?: return
            val player = playerFactory.create()
            player.addListener(
                object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) = onError(player, playable, error)
                },
            )
            if (!playable.isLive && resumePositionMs != C.TIME_UNSET) {
                player.setMediaItem(playable.toMediaItem(), resumePositionMs)
            } else {
                player.setMediaItem(playable.toMediaItem())
            }
            player.prepare()
            player.playWhenReady = true
            _player.value = player
            _state.value = PlayerUiState.Playing
        }

        private fun onError(
            player: ExoPlayer,
            playable: PlaybackSource,
            error: PlaybackException,
        ) {
            if (playable.isLive && error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                // Fell out of the 30 s live window (e.g. after a long pause): jump back to the live edge.
                player.seekToDefaultPosition()
                player.prepare()
                return
            }
            releasePlayer(keepPosition = true)
            _state.value = PlayerUiState.Failed(error.toFailure())
        }

        private fun releasePlayer(keepPosition: Boolean) {
            val player = _player.value ?: return
            if (keepPosition && source?.isLive == false) resumePositionMs = player.currentPosition
            player.release()
            _player.value = null
        }
    }

internal fun PlaybackError.toFailure(): PlayerFailure =
    when (this) {
        is PlaybackError.GeoBlocked -> PlayerFailure.GeoBlocked
        PlaybackError.NotFound -> PlayerFailure.NotFound
        PlaybackError.NoPlayableSource -> PlayerFailure.NoPlayableSource
        is PlaybackError.Network -> PlayerFailure.Network
        is PlaybackError.Server -> PlayerFailure.Other(errorCode ?: "HTTP $httpCode")
        is PlaybackError.UnexpectedResponse -> PlayerFailure.Other("UNEXPECTED_RESPONSE")
    }

internal fun PlaybackException.toFailure(): PlayerFailure =
    when (errorCode) {
        in PlaybackException.ERROR_CODE_DRM_UNSPECIFIED..PlaybackException.ERROR_CODE_DRM_LICENSE_EXPIRED ->
            PlayerFailure.Drm
        in PlaybackException.ERROR_CODE_IO_UNSPECIFIED..PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ->
            PlayerFailure.Network
        else -> PlayerFailure.Other(errorCodeName)
    }
