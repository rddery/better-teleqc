package ca.betterteleqc.tv.feature.player

import androidx.media3.common.PlaybackException
import ca.betterteleqc.tv.core.player.PlaybackError

internal fun PlaybackError.toFailure(): PlayerFailure =
    when (this) {
        is PlaybackError.GeoBlocked -> PlayerFailure.GeoBlocked
        PlaybackError.NotFound -> PlayerFailure.NotFound
        PlaybackError.NotAvailable -> PlayerFailure.NotAvailable
        PlaybackError.NoPlayableSource -> PlayerFailure.NoPlayableSource
        is PlaybackError.Network -> PlayerFailure.Network
        is PlaybackError.Server -> PlayerFailure.Other(errorCode ?: "HTTP $httpCode")
        is PlaybackError.UnexpectedResponse -> PlayerFailure.Other("UNEXPECTED_RESPONSE")
    }

/** DRM range is a licence problem, IO range a network one (a 403/451 on media is kept as Network). */
internal fun PlaybackException.toFailure(): PlayerFailure =
    when (errorCode) {
        in PlaybackException.ERROR_CODE_DRM_UNSPECIFIED..PlaybackException.ERROR_CODE_DRM_LICENSE_EXPIRED ->
            PlayerFailure.Drm
        in PlaybackException.ERROR_CODE_IO_UNSPECIFIED..PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ->
            PlayerFailure.Network
        else -> PlayerFailure.Other(errorCodeName)
    }
