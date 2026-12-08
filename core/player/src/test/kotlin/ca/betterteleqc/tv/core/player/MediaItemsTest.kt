package ca.betterteleqc.tv.core.player

import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MediaItemsTest {
    private val live =
        PlaybackSource(
            videoId = "6406690553112",
            uri = "https://fastly.live.brightcove.com/x/playlist-dash.mpd",
            format = StreamFormat.DASH,
            widevineLicenseUrl = "https://license.live.brightcove.com/lic/wv?token=T",
            textTracks = emptyList(),
            title = "Télé-Québec en direct",
            isLive = true,
            durationMs = null,
        )

    @Test
    fun drmStreamGetsWidevineConfiguration() {
        val item = live.toMediaItem()
        val config = item.localConfiguration!!
        assertThat(config.mimeType).isEqualTo(MimeTypes.APPLICATION_MPD)
        assertThat(config.drmConfiguration!!.scheme).isEqualTo(C.WIDEVINE_UUID)
        assertThat(config.drmConfiguration!!.licenseUri.toString()).isEqualTo(live.widevineLicenseUrl)
        assertThat(item.mediaMetadata.title.toString()).isEqualTo("Télé-Québec en direct")
        assertThat(item.mediaId).isEqualTo("6406690553112")
    }

    @Test
    fun clearStreamHasNoDrmAndCarriesCaptions() {
        val vod =
            live.copy(
                uri = "https://cdn/master.m3u8",
                format = StreamFormat.HLS,
                widevineLicenseUrl = null,
                isLive = false,
                textTracks =
                    listOf(
                        TextTrack("https://cdn/fr.vtt", "fr", "Français", isCaptions = true, isDefault = true),
                    ),
            )
        val config = vod.toMediaItem().localConfiguration!!
        assertThat(config.mimeType).isEqualTo(MimeTypes.APPLICATION_M3U8)
        assertThat(config.drmConfiguration).isNull()
        val subtitle = config.subtitleConfigurations.single()
        assertThat(subtitle.mimeType).isEqualTo(MimeTypes.TEXT_VTT)
        assertThat(subtitle.language).isEqualTo("fr")
        assertThat(subtitle.roleFlags).isEqualTo(C.ROLE_FLAG_CAPTION)
        assertThat(subtitle.selectionFlags).isEqualTo(C.SELECTION_FLAG_DEFAULT)
    }
}
