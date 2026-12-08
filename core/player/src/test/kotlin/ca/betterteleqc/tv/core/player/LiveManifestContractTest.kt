package ca.betterteleqc.tv.core.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.exoplayer.dash.manifest.AdaptationSet
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import ca.betterteleqc.tv.core.testing.Fixtures
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Contract test on a real Télé-Québec live DASH manifest (Brightcove Live, captured 2026-12-08).
 *
 * The manifest declares each ContentProtection once with `refId` and references it from the
 * AdaptationSets with `ref` (DASH 5th edition). If Media3 ignored `ref`, the tracks would look
 * unencrypted and Widevine playback would fail on the device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LiveManifestContractTest {
    private val manifest =
        Fixtures.stream("fixtures/brightcove/live-telequebec.mpd").use {
            DashManifestParser().parse(Uri.parse("https://fastly.live.brightcove.com/live/playlist-dash.mpd"), it)
        }
    private val adaptationSets = manifest.getPeriod(0).adaptationSets

    @Test
    fun isLiveWithVideoAndFrenchAudio() {
        assertThat(manifest.dynamic).isTrue()
        assertThat(adaptationSets.map { it.type }).containsAtLeast(C.TRACK_TYPE_VIDEO, C.TRACK_TYPE_AUDIO)
        val audioLanguages = adaptationSets.ofType(C.TRACK_TYPE_AUDIO).map { it.representations[0].format.language }
        assertThat(audioLanguages).containsExactly("fr", "fr")
    }

    @Test
    fun everyVideoAndAudioRepresentationCarriesWidevineDrmData() {
        val tracks = adaptationSets.ofType(C.TRACK_TYPE_VIDEO) + adaptationSets.ofType(C.TRACK_TYPE_AUDIO)
        val representations = tracks.flatMap { it.representations }
        assertThat(representations).isNotEmpty()
        representations.forEach { representation ->
            val drm = representation.format.drmInitData
            assertThat(drm).isNotNull()
            val schemes = (0 until drm!!.schemeDataCount).map { drm.get(it).uuid }
            assertThat(schemes).contains(C.WIDEVINE_UUID)
        }
    }

    @Test
    fun maxVideoHeightIs720() {
        val heights =
            adaptationSets
                .ofType(C.TRACK_TYPE_VIDEO)
                .flatMap { set -> set.representations.map { it.format.height } }
        assertThat(heights.max()).isEqualTo(720)
    }

    private fun List<AdaptationSet>.ofType(type: Int) = filter { it.type == type }
}
