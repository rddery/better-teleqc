package ca.betterteleqc.tv.core.player

import ca.betterteleqc.tv.core.player.brightcove.BrightcoveSourceDto
import ca.betterteleqc.tv.core.player.brightcove.BrightcoveTextTrackDto

/**
 * Picks the stream to play from a Brightcove `sources` list.
 *
 * Ranking (best first):
 * 1. clear adaptive (DASH, then HLS): no DRM round trip;
 * 2. DASH + Widevine: CENC, the most reliable DRM path in Media3 on older Fire OS;
 * 3. HLS + Widevine;
 * 4. clear progressive MP4 (fixed bitrate, last resort).
 * FairPlay and PlayReady-only sources are ignored. `http:` sources are dropped when any `https:` one exists.
 */
object SourceSelector {
    private const val WIDEVINE = "com.widevine.alpha"

    data class Choice(
        val uri: String,
        val format: StreamFormat,
        val widevineLicenseUrl: String?,
        val vmap: String? = null,
    )

    fun select(
        sources: List<BrightcoveSourceDto>,
        widevineSupported: Boolean,
    ): Choice? {
        val withUri = sources.filter { !it.src.isNullOrBlank() }
        val anyHttps = withUri.any { it.src!!.startsWith("https:") }
        return withUri
            .filter { !anyHttps || it.src!!.startsWith("https:") }
            .mapNotNull { candidate(it, widevineSupported) }
            .minByOrNull { it.second }
            ?.first
    }

    private enum class Protection { CLEAR, WIDEVINE, UNSUPPORTED }

    /** Rank per (format, protection); a missing pair means "never play this kind of source". */
    private val ranks =
        mapOf(
            (StreamFormat.DASH to Protection.CLEAR) to 0,
            (StreamFormat.HLS to Protection.CLEAR) to 1,
            (StreamFormat.DASH to Protection.WIDEVINE) to 2,
            (StreamFormat.HLS to Protection.WIDEVINE) to 3,
            (StreamFormat.PROGRESSIVE to Protection.CLEAR) to 4,
        )

    private fun candidate(
        source: BrightcoveSourceDto,
        widevineSupported: Boolean,
    ): Pair<Choice, Int>? {
        val license = source.keySystems[WIDEVINE]?.licenseUrl
        val protection =
            when {
                source.keySystems.isEmpty() -> Protection.CLEAR
                license != null && widevineSupported -> Protection.WIDEVINE
                else -> Protection.UNSUPPORTED
            }
        val format = formatOf(source)
        val rank = format?.let { ranks[it to protection] }
        val drmLicense = license.takeIf { protection == Protection.WIDEVINE }
        return if (format == null ||
            rank == null
        ) {
            null
        } else {
            Choice(source.src!!, format, drmLicense, source.vmap) to rank
        }
    }

    private fun formatOf(source: BrightcoveSourceDto): StreamFormat? {
        val type = source.type?.lowercase()
        val path = source.src!!.substringBefore('?').lowercase()
        return when {
            type == "application/dash+xml" || path.endsWith(".mpd") -> StreamFormat.DASH
            type == "application/x-mpegurl" || type == "application/vnd.apple.mpegurl" || path.endsWith(".m3u8") ->
                StreamFormat.HLS
            source.container.equals("MP4", ignoreCase = true) || path.endsWith(".mp4") -> StreamFormat.PROGRESSIVE
            else -> null
        }
    }

    /** Sidecar WebVTT captions and subtitles; chapters/metadata tracks are dropped. */
    fun textTracks(tracks: List<BrightcoveTextTrackDto>): List<TextTrack> =
        tracks
            .filter { it.kind == "captions" || it.kind == "subtitles" }
            .filter { !it.src.isNullOrBlank() && it.src.startsWith("https:") }
            .filter {
                it.mimeType == null ||
                    it.mimeType == "text/vtt" ||
                    it.src!!
                        .substringBefore(
                            '?',
                        ).endsWith(".vtt")
            }.map {
                TextTrack(
                    uri = it.src!!,
                    language = it.srclang,
                    label = it.label,
                    isCaptions = it.kind == "captions",
                    isDefault = it.default,
                )
            }
}
