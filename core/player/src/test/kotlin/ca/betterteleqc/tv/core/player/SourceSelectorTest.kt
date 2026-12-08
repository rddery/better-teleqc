package ca.betterteleqc.tv.core.player

import ca.betterteleqc.tv.core.network.TeleQcJson
import ca.betterteleqc.tv.core.player.brightcove.BrightcoveKeySystemDto
import ca.betterteleqc.tv.core.player.brightcove.BrightcoveSourceDto
import ca.betterteleqc.tv.core.player.brightcove.BrightcoveVideoDto
import ca.betterteleqc.tv.core.testing.Fixtures
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SourceSelectorTest {
    private fun fixture(name: String) =
        TeleQcJson.decodeFromString(BrightcoveVideoDto.serializer(), Fixtures.read("fixtures/brightcove/$name"))

    @Test
    fun liveFixturePicksDashWidevine() {
        val choice = SourceSelector.select(fixture("playback-live-telequebec.json").sources, widevineSupported = true)!!
        assertThat(choice.format).isEqualTo(StreamFormat.DASH)
        assertThat(choice.uri).endsWith("/playlist-dash.mpd")
        assertThat(choice.widevineLicenseUrl).startsWith("https://license.live.brightcove.com/lic/wv?token=")
    }

    @Test
    fun liveFixtureWithoutWidevineHasNothingPlayable() {
        // Every live source is DRM-protected (FairPlay, Widevine or PlayReady).
        assertThat(SourceSelector.select(fixture("playback-live-telequebec.json").sources, widevineSupported = false))
            .isNull()
    }

    @Test
    fun vodPrefersClearHttpsHlsAndKeepsItsVmap() {
        val choice =
            SourceSelector.select(
                fixture("playback-vod-ssai-synthetic.json").sources,
                widevineSupported = true,
            )!!
        assertThat(choice.format).isEqualTo(StreamFormat.HLS)
        assertThat(choice.uri).startsWith("https://manifest.prod.boltdns.net/manifest/v1/hls/")
        assertThat(choice.widevineLicenseUrl).isNull()
        assertThat(choice.vmap).startsWith("https://ssai.api.brightcove.com/")
    }

    @Test
    fun dashWidevineBeatsHlsWidevine() {
        val sources =
            listOf(
                drmSource("https://cdn/a.m3u8", "application/x-mpegURL"),
                drmSource("https://cdn/a.mpd", "application/dash+xml"),
            )
        assertThat(SourceSelector.select(sources, widevineSupported = true)!!.format).isEqualTo(StreamFormat.DASH)
    }

    @Test
    fun progressiveMp4IsTheLastResort() {
        val sources =
            listOf(
                drmSource("https://cdn/a.mpd", "application/dash+xml"),
                BrightcoveSourceDto(src = "https://cdn/high.mp4", container = "MP4"),
            )
        assertThat(SourceSelector.select(sources, widevineSupported = false)!!.format)
            .isEqualTo(StreamFormat.PROGRESSIVE)
        assertThat(SourceSelector.select(sources, widevineSupported = true)!!.format).isEqualTo(StreamFormat.DASH)
    }

    @Test
    fun httpIsUsedOnlyWhenThereIsNoHttps() {
        val http = listOf(BrightcoveSourceDto(src = "http://cdn/a.m3u8", type = "application/x-mpegURL"))
        assertThat(SourceSelector.select(http, widevineSupported = true)!!.uri).isEqualTo("http://cdn/a.m3u8")
    }

    @Test
    fun playReadyOnlyAndUnknownSourcesAreIgnored() {
        val sources =
            listOf(
                BrightcoveSourceDto(
                    src = "https://cdn/a.mpd",
                    type = "application/dash+xml",
                    keySystems = mapOf("com.microsoft.playready" to BrightcoveKeySystemDto("https://lic/pr")),
                ),
                BrightcoveSourceDto(src = "https://cdn/a.flv", type = "video/x-flv"),
                BrightcoveSourceDto(src = null, type = "application/dash+xml"),
            )
        assertThat(SourceSelector.select(sources, widevineSupported = true)).isNull()
    }

    @Test
    fun textTracksKeepHttpsCaptionsOnly() {
        val tracks = SourceSelector.textTracks(fixture("playback-vod-ssai-synthetic.json").textTracks)
        assertThat(tracks).hasSize(1)
        assertThat(tracks[0].language).isEqualTo("fr")
        assertThat(tracks[0].isCaptions).isTrue()
        assertThat(tracks[0].uri).endsWith("captions-fr.vtt")
    }

    private fun drmSource(
        src: String,
        type: String,
    ) = BrightcoveSourceDto(
        src = src,
        type = type,
        keySystems = mapOf("com.widevine.alpha" to BrightcoveKeySystemDto("https://lic/wv")),
    )
}
