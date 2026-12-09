package ca.betterteleqc.tv.core.player

import ca.betterteleqc.tv.core.player.brightcove.BrightcoveConfig
import ca.betterteleqc.tv.core.player.brightcove.BrightcoveErrorDto
import ca.betterteleqc.tv.core.player.brightcove.BrightcovePlaybackApi
import ca.betterteleqc.tv.core.player.brightcove.BrightcoveVideoDto
import ca.betterteleqc.tv.core.player.brightcove.SsaiSession
import ca.betterteleqc.tv.core.player.brightcove.Vmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject

/** Turns a [PlaybackRequest] into something playable, or a typed [PlaybackError]. */
interface PlaybackResolver {
    suspend fun resolve(request: PlaybackRequest): PlaybackResult
}

/** Brightcove Playback API → [PlaybackSource]. See docs/api/ENDPOINTS.md §2.1. */
class BrightcovePlaybackResolver
    @Inject
    constructor(
        private val api: BrightcovePlaybackApi,
        private val okHttpClient: OkHttpClient,
        private val json: Json,
        private val drm: DrmCapabilities,
    ) : PlaybackResolver {
        override suspend fun resolve(request: PlaybackRequest): PlaybackResult {
            if (!VIDEO_ID.matches(request.videoId)) return PlaybackResult.Failure(PlaybackError.NotFound)
            // ad_config_id on a live id makes Brightcove answer 502 VIDEO_URLS_RETRIEVE_FAILURE.
            val adConfigId = request.adConfigId?.takeUnless { request.isLive }
            return try {
                val response =
                    api.video(BrightcoveConfig.ACCOUNT_ID, request.videoId, BrightcoveConfig.ACCEPT, adConfigId)
                val body = (if (response.isSuccessful) response.body() else response.errorBody())?.string().orEmpty()
                if (response.isSuccessful) {
                    toSource(request, json.decodeFromString(BrightcoveVideoDto.serializer(), body))
                } else {
                    PlaybackResult.Failure(toError(response.code(), body))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                PlaybackResult.Failure(PlaybackError.Network(e))
            } catch (e: SerializationException) {
                PlaybackResult.Failure(PlaybackError.UnexpectedResponse(e))
            }
        }

        private suspend fun toSource(
            request: PlaybackRequest,
            video: BrightcoveVideoDto,
        ): PlaybackResult {
            val choice =
                SourceSelector.select(video.sources, drm.widevineSupported)
                    ?: return PlaybackResult.Failure(PlaybackError.NoPlayableSource)
            val ssai = choice.vmap?.let { fetchSsai(it) }
            val isLive = request.isLive || video.duration == LIVE_DURATION
            return PlaybackResult.Success(
                PlaybackSource(
                    videoId = request.videoId,
                    uri = ssai?.contentUri ?: choice.uri,
                    format = choice.format,
                    widevineLicenseUrl = choice.widevineLicenseUrl,
                    textTracks = SourceSelector.textTracks(video.textTracks),
                    title = request.title ?: video.name,
                    isLive = isLive,
                    durationMs = video.duration?.takeIf { !isLive && it > 0 },
                    adBreaks = ssai?.adBreaks.orEmpty(),
                ),
            )
        }

        /** Best effort: if the VMAP can't be read, the source's own `src` still plays (without the SSAI session). */
        private suspend fun fetchSsai(vmapUrl: String): SsaiSession? =
            withContext(Dispatchers.IO) {
                runCatching {
                    okHttpClient.newCall(Request.Builder().url(vmapUrl).build()).execute().use { response ->
                        if (response.isSuccessful) Vmap.parse(response.body.charStream()) else null
                    }
                }.getOrNull()
            }

        private fun toError(
            httpCode: Int,
            body: String,
        ): PlaybackError {
            val error =
                runCatching { json.decodeFromString<List<BrightcoveErrorDto>>(body).firstOrNull() }.getOrNull()
            return when {
                error?.errorSubcode == "CLIENT_GEO" -> PlaybackError.GeoBlocked(error.clientGeo)
                error.isNotAvailable() -> PlaybackError.NotAvailable
                httpCode == HTTP_NOT_FOUND || error?.errorCode == "VIDEO_NOT_FOUND" -> PlaybackError.NotFound
                else -> PlaybackError.Server(httpCode, error?.errorCode)
            }
        }

        /** Scheduling (`VIDEO_NOT_PLAYABLE`, start/end dates) and availability subcodes of `ACCESS_DENIED`. */
        private fun BrightcoveErrorDto?.isNotAvailable(): Boolean =
            this != null &&
                (errorCode in NOT_AVAILABLE_CODES || errorSubcode in NOT_AVAILABLE_CODES)

        private companion object {
            val NOT_AVAILABLE_CODES =
                setOf(
                    "VIDEO_NOT_PLAYABLE",
                    "NOT_AVAILABLE",
                    "VIDEO_NOT_AVAILABLE",
                    "VIDEO_NOT_STARTED",
                    "VIDEO_NOT_YET_AVAILABLE",
                    "VIDEO_EXPIRED",
                    "VIDEO_SCHEDULED",
                    "SCHEDULED",
                    "EXPIRED",
                )
            val VIDEO_ID = Regex("^(ref:)?[A-Za-z0-9_-]{1,64}$")
            const val LIVE_DURATION = -1L
            const val HTTP_NOT_FOUND = 404
        }
    }
