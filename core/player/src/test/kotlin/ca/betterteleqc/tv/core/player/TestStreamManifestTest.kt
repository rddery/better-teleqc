package ca.betterteleqc.tv.core.player

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.dash.manifest.DashManifest
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.test.core.app.ApplicationProvider
import ca.betterteleqc.tv.core.testing.TestStream
import com.google.common.truth.Truth.assertThat
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Checks the bundled local test stream with Media3's own manifest parser, so mistakes in the stream or in how the
 * instrumented tests describe it show up here before CI.
 */
@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TestStreamManifestTest {
    private val installed = TestStream.install(ApplicationProvider.getApplicationContext<Context>())

    private fun parse(): DashManifest =
        File(installed.directory, TestStream.MANIFEST).inputStream().use {
            DashManifestParser().parse(installed.manifestUri.toUri(), it)
        }

    @Test
    fun installCopiesTheManifestSegmentsAndCaptions() {
        val names =
            installed.directory
                .list()
                .orEmpty()
                .toList()
        assertThat(names).containsAtLeast(TestStream.MANIFEST, TestStream.SUBTITLES, "init-0.m4s", "chunk-3-00008.m4s")
        assertThat(installed.manifestUri).startsWith("file:///")
        assertThat(installed.subtitlesUri).endsWith(TestStream.SUBTITLES)
    }

    @Test
    fun isAFourteenSecondStaticPresentation() {
        val manifest = parse()
        assertThat(manifest.dynamic).isFalse()
        assertThat(manifest.durationMs).isEqualTo(TestStream.DURATION_MS)
        assertThat(manifest.periodCount).isEqualTo(1)
        assertThat(manifest.getPeriod(0).adaptationSets).hasSize(3)
    }

    @Test
    fun hasTwoVideoSizes() {
        val video = parse().getPeriod(0).adaptationSets.single { it.type == C.TRACK_TYPE_VIDEO }
        assertThat(video.representations.map { it.format.height }).containsExactlyElementsIn(TestStream.VIDEO_HEIGHTS)
        assertThat(
            video.representations.map { it.format.sampleMimeType }.distinct(),
        ).containsExactly(MimeTypes.VIDEO_H264)
    }

    @Test
    fun hasTwoFrenchAudioTracksAndOnlyTheSecondIsAudioDescription() {
        val audio = parse().getPeriod(0).adaptationSets.filter { it.type == C.TRACK_TYPE_AUDIO }
        assertThat(audio).hasSize(2)
        val formats = audio.map { it.representations.single().format }
        assertThat(formats.map { it.language }).containsExactly("fr", "fr")
        assertThat(formats.map { it.sampleMimeType }.distinct()).containsExactly(MimeTypes.AUDIO_AAC)
        assertThat(formats[0].roleFlags and C.ROLE_FLAG_DESCRIBES_VIDEO).isEqualTo(0)
        assertThat(formats[1].roleFlags and C.ROLE_FLAG_DESCRIBES_VIDEO).isEqualTo(C.ROLE_FLAG_DESCRIBES_VIDEO)
    }

    @Test
    fun captionsAreFrenchWebVttWithACueEveryTwoSeconds() {
        val text = File(installed.directory, TestStream.SUBTITLES).readText()
        assertThat(text).startsWith("WEBVTT")
        assertThat(text.lines().filter { it.startsWith("Sous-titre ") }).hasSize(7)
        assertThat(text).contains("00:00:02.000 --> 00:00:02.800")
    }

    private val client = OkHttpClient.Builder().addInterceptor(installed.interceptor).build()

    private fun get(
        url: String,
        range: String? = null,
    ) = client
        .newCall(
            Request
                .Builder()
                .url(url)
                .apply { range?.let { header("Range", it) } }
                .build(),
        ).execute()

    @Test
    fun interceptorServesTheFilesOverHttpsUrls() {
        get(installed.manifestUrl).use {
            assertThat(it.code).isEqualTo(200)
            assertThat(it.header("Content-Type")).isEqualTo("application/dash+xml")
            assertThat(it.body.string()).contains("<MPD")
        }
        get(installed.subtitlesUrl).use { assertThat(it.body.string()).startsWith("WEBVTT") }
        get("https://${TestStream.HOST}/missing.m4s").use { assertThat(it.code).isEqualTo(404) }
    }

    @Test
    fun interceptorHonoursRanges() {
        val whole = File(installed.directory, "init-0.m4s").readBytes()
        get("https://${TestStream.HOST}/init-0.m4s", "bytes=4-7").use {
            assertThat(it.code).isEqualTo(206)
            assertThat(it.header("Content-Range")).isEqualTo("bytes 4-7/${whole.size}")
            assertThat(it.body.bytes()).isEqualTo(whole.copyOfRange(4, 8))
        }
        get("https://${TestStream.HOST}/init-0.m4s", "bytes=10-").use {
            assertThat(it.body.bytes()).isEqualTo(whole.copyOfRange(10, whole.size))
        }
    }
}
