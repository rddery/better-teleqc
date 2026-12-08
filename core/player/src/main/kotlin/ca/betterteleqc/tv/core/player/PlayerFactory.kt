package ca.betterteleqc.tv.core.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DefaultDrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.OkHttpClient
import javax.inject.Inject

/**
 * Builds the ExoPlayer used for all playback. Stock Media3 (Amazon's Fire OS 14 guidance points to the Media3
 * migration). Manifests, segments and DRM license requests share the app's OkHttp client.
 * Uses Media3's `@UnstableApi` builders (OkHttp data source, DRM provider, load control) on purpose.
 */
@OptIn(UnstableApi::class)
class PlayerFactory
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val okHttpClient: OkHttpClient,
    ) {
        fun create(): ExoPlayer {
            val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            val drmProvider =
                DefaultDrmSessionManagerProvider().apply {
                    setDrmHttpDataSourceFactory(
                        dataSourceFactory,
                    )
                }
            val mediaSourceFactory =
                DefaultMediaSourceFactory(context)
                    .setDataSourceFactory(dataSourceFactory)
                    .setDrmSessionManagerProvider(drmProvider)
            // Fall back to another decoder if the first one fails to initialise (common on low-end sticks).
            val renderersFactory = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
            return ExoPlayer
                .Builder(context, renderersFactory)
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(lowMemoryLoadControl())
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    // handleAudioFocus
                    true,
                ).setHandleAudioBecomingNoisy(true)
                .build()
        }

        /**
         * Smaller buffers than Media3's defaults (50 s max) for the 1 GB Fire TV Stick Lite. Starting values, to be
         * tuned on the device (Phase 8).
         */
        private fun lowMemoryLoadControl() =
            DefaultLoadControl
                .Builder()
                .setBufferDurationsMs(MIN_BUFFER_MS, MAX_BUFFER_MS, START_BUFFER_MS, REBUFFER_MS)
                .build()

        private companion object {
            const val MIN_BUFFER_MS = 15_000
            const val MAX_BUFFER_MS = 30_000
            const val START_BUFFER_MS = 2_500
            const val REBUFFER_MS = 5_000
        }
    }
