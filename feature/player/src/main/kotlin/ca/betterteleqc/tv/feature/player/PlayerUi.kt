package ca.betterteleqc.tv.feature.player

import ca.betterteleqc.tv.core.model.QualityCap

/*
 * The contract between the player's engine (PlayerViewModel: ExoPlayer, resume, up next, tracks) and its
 * stateless Compose UI (PlayerContent: video, controls, track picker, up next card, errors). Everything the UI
 * draws is in [PlayerUiState]; everything it can ask for is a [PlayerAction]. Times are in milliseconds.
 */

/** Everything the player screen draws. */
data class PlayerUiState(
    val phase: PlayerPhase = PlayerPhase.Loading,
    val info: PlayerInfo = PlayerInfo(),
    val playback: PlaybackStatus = PlaybackStatus(),
    val timeline: Timeline = Timeline(),
    val tracks: TrackMenu = TrackMenu(),
    /** Shown from the play-next chapter (credits) to the end; null when there is no next episode. */
    val upNext: UpNext? = null,
)

sealed interface PlayerPhase {
    /** Resolving the stream or buffering the first frames. */
    data object Loading : PlayerPhase

    /** The player exists and the video surface is drawn (it may still rebuffer: see [PlaybackStatus]). */
    data object Ready : PlayerPhase

    data class Failed(
        val failure: PlayerFailure,
    ) : PlayerPhase
}

/** The title overlay: "Épique" / "S1 Épisode 3 · Le grand départ", or the channel for live. */
data class PlayerInfo(
    val title: String? = null,
    val subtitle: String? = null,
    val isLive: Boolean = false,
)

data class PlaybackStatus(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    /** 0 while unknown (and for live). */
    val durationMs: Long = 0,
    val bufferedMs: Long = 0,
    val isEnded: Boolean = false,
)

/** Marks on the progress bar. */
data class Timeline(
    /** SSAI ad breaks in the stitched timeline. */
    val adBreaks: List<AdBreakMark> = emptyList(),
    /** Where the credits start and the up next card appears; null when unknown. */
    val playNextAtMs: Long? = null,
    /** True while the position is inside an ad break: Back then asks before leaving, seeking is limited. */
    val inAd: Boolean = false,
)

data class AdBreakMark(
    val startMs: Long,
    /** 0 when the VMAP gives no duration. */
    val durationMs: Long,
)

/** The track picker (Menu key, or the CC button). Options are in display order; [TrackOption.selected] marks one. */
data class TrackMenu(
    /** Subtitle and caption tracks; "Désactivés" is drawn by the UI and selected when none is. */
    val subtitles: List<TrackOption> = emptyList(),
    /** Audio tracks, described video ("Vidéodescription") included; hidden when there is only one. */
    val audio: List<TrackOption> = emptyList(),
    val quality: QualityCap = QualityCap.Auto,
)

data class TrackOption(
    /** Stable id for [PlayerAction.SelectSubtitles] / [PlayerAction.SelectAudio]. */
    val id: String,
    /** Ready to show: "Français", "Français (malentendants)", "Vidéodescription". */
    val label: String,
    val language: String?,
    val selected: Boolean,
    /** Captions for the deaf and hard of hearing, or an audio description track. */
    val isAccessibility: Boolean = false,
)

data class UpNext(
    val title: String,
    val subtitle: String?,
    val imageUrl: String?,
    /** Seconds before the next episode starts by itself; null when autoplay is off or the countdown stopped. */
    val countdownSeconds: Int?,
)

sealed interface PlayerAction {
    data object PlayPause : PlayerAction

    data object Play : PlayerAction

    data object Pause : PlayerAction

    /** ±10 s from the remote or the buttons; while scrubbing the UI sends [SeekTo] once the key is released. */
    data class SeekBy(
        val deltaMs: Long,
    ) : PlayerAction

    data class SeekTo(
        val positionMs: Long,
    ) : PlayerAction

    /** null turns subtitles off. */
    data class SelectSubtitles(
        val id: String?,
    ) : PlayerAction

    data class SelectAudio(
        val id: String,
    ) : PlayerAction

    data class SelectQuality(
        val cap: QualityCap,
    ) : PlayerAction

    /** "Regarder maintenant" on the up next card. */
    data object PlayNextNow : PlayerAction

    /** "Annuler" on the up next card: no autoplay for this episode. */
    data object DismissUpNext : PlayerAction

    data object Retry : PlayerAction
}

/** What went wrong, from the Playback API or from the player itself. */
sealed interface PlayerFailure {
    data object GeoBlocked : PlayerFailure

    data object NotFound : PlayerFailure

    /** Not available yet, or no longer (Brightcove schedule / availability window). */
    data object NotAvailable : PlayerFailure

    data object NoPlayableSource : PlayerFailure

    data object Network : PlayerFailure

    data object Drm : PlayerFailure

    data class Other(
        val code: String,
    ) : PlayerFailure
}
