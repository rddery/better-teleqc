package ca.betterteleqc.tv.feature.player

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import ca.betterteleqc.tv.core.player.PlaybackError
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.IOException

@OptIn(UnstableApi::class)
class PlayerFailureTest {
    @Test
    fun resolverErrors() {
        assertThat(PlaybackError.GeoBlocked("us").toFailure()).isEqualTo(PlayerFailure.GeoBlocked)
        assertThat(PlaybackError.NotFound.toFailure()).isEqualTo(PlayerFailure.NotFound)
        assertThat(PlaybackError.NotAvailable.toFailure()).isEqualTo(PlayerFailure.NotAvailable)
        assertThat(PlaybackError.NoPlayableSource.toFailure()).isEqualTo(PlayerFailure.NoPlayableSource)
        assertThat(PlaybackError.Network(IOException()).toFailure()).isEqualTo(PlayerFailure.Network)
        assertThat(PlaybackError.Server(502, "VIDEO_URLS_RETRIEVE_FAILURE").toFailure())
            .isEqualTo(PlayerFailure.Other("VIDEO_URLS_RETRIEVE_FAILURE"))
        assertThat(PlaybackError.Server(503, null).toFailure()).isEqualTo(PlayerFailure.Other("HTTP 503"))
    }

    @Test
    fun playerErrors() {
        fun failure(code: Int) = PlaybackException("x", null, code).toFailure()
        assertThat(failure(PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED)).isEqualTo(PlayerFailure.Drm)
        assertThat(failure(PlaybackException.ERROR_CODE_DRM_DISALLOWED_OPERATION)).isEqualTo(PlayerFailure.Drm)
        assertThat(failure(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)).isEqualTo(PlayerFailure.Network)
        assertThat(failure(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)).isEqualTo(PlayerFailure.Network)
        assertThat(failure(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED))
            .isEqualTo(PlayerFailure.Other("ERROR_CODE_DECODER_INIT_FAILED"))
    }
}
