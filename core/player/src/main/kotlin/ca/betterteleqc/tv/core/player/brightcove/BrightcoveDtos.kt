package ca.betterteleqc.tv.core.player.brightcove

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Brightcove Playback API video (`GET /playback/v1/accounts/{account}/videos/{id}`), only the fields the
 * player uses. Every field is optional: see docs/api/ENDPOINTS.md §2.1 and the fixtures in
 * `core/player/src/test/resources/fixtures/brightcove/`.
 */
@Serializable
data class BrightcoveVideoDto(
    val id: String? = null,
    val name: String? = null,
    /** Milliseconds; -1 for live. */
    val duration: Long? = null,
    val poster: String? = null,
    val sources: List<BrightcoveSourceDto> = emptyList(),
    @SerialName("text_tracks") val textTracks: List<BrightcoveTextTrackDto> = emptyList(),
)

@Serializable
data class BrightcoveSourceDto(
    val src: String? = null,
    /** MIME type: `application/dash+xml`, `application/x-mpegURL`, or absent for progressive MP4. */
    val type: String? = null,
    val container: String? = null,
    val codecs: String? = null,
    /** Key system id (`com.widevine.alpha`, …) to its license endpoints. Empty for clear streams. */
    @SerialName("key_systems") val keySystems: Map<String, BrightcoveKeySystemDto> = emptyMap(),
    /** Present when the request had `ad_config_id` (SSAI): the VMAP names the stitched manifest to play. */
    val vmap: String? = null,
)

@Serializable
data class BrightcoveKeySystemDto(
    @SerialName("license_url") val licenseUrl: String? = null,
)

@Serializable
data class BrightcoveTextTrackDto(
    val src: String? = null,
    val srclang: String? = null,
    val label: String? = null,
    /** `captions`, `subtitles`, `chapters`, `metadata`, … */
    val kind: String? = null,
    @SerialName("mime_type") val mimeType: String? = null,
    val default: Boolean = false,
)

/** Error bodies are a JSON array of these. */
@Serializable
data class BrightcoveErrorDto(
    @SerialName("error_code") val errorCode: String? = null,
    @SerialName("error_subcode") val errorSubcode: String? = null,
    val message: String? = null,
    @SerialName("client_geo") val clientGeo: String? = null,
)
