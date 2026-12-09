package ca.betterteleqc.tv.core.player

import ca.betterteleqc.tv.core.network.TeleQcJson
import ca.betterteleqc.tv.core.network.teleQcOkHttpClient
import ca.betterteleqc.tv.core.player.brightcove.AdBreak
import ca.betterteleqc.tv.core.player.brightcove.BrightcoveConfig
import ca.betterteleqc.tv.core.testing.Fixtures
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlaybackResolverTest {
    private val server = MockWebServer()
    private var widevine = true
    private lateinit var resolver: BrightcovePlaybackResolver

    @Before
    fun setUp() {
        server.start()
        val client = teleQcOkHttpClient()
        resolver =
            BrightcovePlaybackResolver(
                api = brightcoveRetrofit(server.url("/").toString(), client, TeleQcJson),
                okHttpClient = client,
                json = TeleQcJson,
                drm =
                    object : DrmCapabilities {
                        override val widevineSupported get() = widevine
                    },
            )
    }

    @After
    fun tearDown() = server.close()

    @Test
    fun liveResolvesToDashWidevineAndNeverSendsAdConfig() =
        runTest {
            server.enqueue(json(200, Fixtures.read("fixtures/brightcove/playback-live-telequebec.json")))

            val result = resolver.resolve(PlaybackRequest("6406690553112", adConfigId = "ff956be5", isLive = true))

            val source = (result as PlaybackResult.Success).source
            assertThat(source.format).isEqualTo(StreamFormat.DASH)
            assertThat(source.isLive).isTrue()
            assertThat(source.durationMs).isNull()
            assertThat(source.title).isEqualTo("Télé-Québec en direct")
            val request = server.take()
            assertThat(request.url.encodedPath)
                .isEqualTo("/playback/v1/accounts/${BrightcoveConfig.ACCOUNT_ID}/videos/6406690553112")
            assertThat(request.url.queryParameter("ad_config_id")).isNull()
            assertThat(request.headers["Accept"]).isEqualTo(BrightcoveConfig.ACCEPT)
            assertThat(request.headers["User-Agent"]).contains("better-teleqc")
        }

    @Test
    fun durationMinusOneMeansLiveEvenIfTheCallerDidNotSaySo() =
        runTest {
            server.enqueue(json(200, Fixtures.read("fixtures/brightcove/playback-live-telequebec.json")))
            val source = (resolver.resolve(PlaybackRequest("6406690553112")) as PlaybackResult.Success).source
            assertThat(source.isLive).isTrue()
        }

    @Test
    fun vodWithAdConfigFollowsTheVmapToTheSsaiSession() =
        runTest {
            val vmapUrl = server.url("/vmap").toString()
            val vod =
                Fixtures
                    .read("fixtures/brightcove/playback-vod-ssai-synthetic.json")
                    .replace(
                        "https://ssai.api.brightcove.com/playback/v1/accounts/6150020952001/vmap?token=TEST",
                        vmapUrl,
                    )
            server.enqueue(json(200, vod))
            server.enqueue(MockResponse.Builder().body(Fixtures.read("fixtures/brightcove/vmap-synthetic.xml")).build())

            val result = resolver.resolve(PlaybackRequest("ref:100771740", adConfigId = "ff956be5"))

            val source = (result as PlaybackResult.Success).source
            assertThat(source.uri).endsWith("/session/TEST/master.m3u8")
            assertThat(source.adBreaks).containsExactly(AdBreak(0, 45_500), AdBreak(750_500, 0)).inOrder()
            assertThat(source.durationMs).isEqualTo(2_695_000)
            assertThat(source.textTracks.map { it.language }).containsExactly("fr")
            val papi = server.take()
            assertThat(papi.url.encodedPath).endsWith("/videos/ref:100771740")
            assertThat(papi.url.queryParameter("ad_config_id")).isEqualTo("ff956be5")
            assertThat(server.take().url.encodedPath).isEqualTo("/vmap")
        }

    @Test
    fun unreadableVmapFallsBackToTheSourceItself() =
        runTest {
            val vod =
                Fixtures
                    .read("fixtures/brightcove/playback-vod-ssai-synthetic.json")
                    .replace(
                        "https://ssai.api.brightcove.com/playback/v1/accounts/6150020952001/vmap?token=TEST",
                        server.url("/vmap").toString(),
                    )
            server.enqueue(json(200, vod))
            server.enqueue(MockResponse.Builder().code(500).build())

            val source =
                (
                    resolver.resolve(
                        PlaybackRequest("ref:100771740", adConfigId = "x"),
                    ) as PlaybackResult.Success
                ).source
            assertThat(source.uri).startsWith("https://manifest.prod.boltdns.net/manifest/v1/hls/")
            assertThat(source.adBreaks).isEmpty()
        }

    @Test
    fun geoBlockIsRecognised() =
        runTest {
            server.enqueue(json(403, Fixtures.read("fixtures/brightcove/playback-error-geo.json")))
            assertThat(resolver.resolve(PlaybackRequest("ref:100771740")))
                .isEqualTo(PlaybackResult.Failure(PlaybackError.GeoBlocked("us")))
        }

    @Test
    fun availabilityWindowErrorsMapToNotAvailable() =
        runTest {
            listOf("VIDEO_NOT_PLAYABLE", "NOT_AVAILABLE", "VIDEO_EXPIRED").forEach { subcode ->
                server.enqueue(
                    json(403, """[{"error_code":"ACCESS_DENIED","error_subcode":"$subcode","message":"x"}]"""),
                )
                assertThat(resolver.resolve(PlaybackRequest("ref:1")))
                    .isEqualTo(PlaybackResult.Failure(PlaybackError.NotAvailable))
            }
            server.enqueue(json(403, """[{"error_code":"VIDEO_NOT_PLAYABLE","message":"x"}]"""))
            assertThat(resolver.resolve(PlaybackRequest("ref:1")))
                .isEqualTo(PlaybackResult.Failure(PlaybackError.NotAvailable))
        }

    @Test
    fun otherAccessDeniedStaysAServerError() =
        runTest {
            server.enqueue(json(403, """[{"error_code":"ACCESS_DENIED","error_subcode":"CLIENT_IP"}]"""))
            assertThat(resolver.resolve(PlaybackRequest("ref:1")))
                .isEqualTo(PlaybackResult.Failure(PlaybackError.Server(403, "ACCESS_DENIED")))
        }

    @Test
    fun notFoundAndServerErrors() =
        runTest {
            server.enqueue(json(404, """[{"error_code":"VIDEO_NOT_FOUND","message":"x"}]"""))
            assertThat(
                resolver.resolve(PlaybackRequest("ref:1")),
            ).isEqualTo(PlaybackResult.Failure(PlaybackError.NotFound))

            server.enqueue(json(502, """[{"error_code":"VIDEO_URLS_RETRIEVE_FAILURE"}]"""))
            assertThat(resolver.resolve(PlaybackRequest("ref:1")))
                .isEqualTo(PlaybackResult.Failure(PlaybackError.Server(502, "VIDEO_URLS_RETRIEVE_FAILURE")))

            server.enqueue(
                MockResponse
                    .Builder()
                    .code(503)
                    .body("<html>oops</html>")
                    .build(),
            )
            assertThat(resolver.resolve(PlaybackRequest("ref:1")))
                .isEqualTo(PlaybackResult.Failure(PlaybackError.Server(503, null)))
        }

    @Test
    fun drmOnlyStreamOnADeviceWithoutWidevine() =
        runTest {
            widevine = false
            server.enqueue(json(200, Fixtures.read("fixtures/brightcove/playback-live-telequebec.json")))
            assertThat(resolver.resolve(PlaybackRequest("6406690553112", isLive = true)))
                .isEqualTo(PlaybackResult.Failure(PlaybackError.NoPlayableSource))
        }

    @Test
    fun networkFailure() =
        runTest {
            server.close()
            val result = resolver.resolve(PlaybackRequest("6406690553112"))
            assertThat((result as PlaybackResult.Failure).error).isInstanceOf(PlaybackError.Network::class.java)
        }

    @Test
    fun malformedIdsNeverReachTheNetwork() =
        runTest {
            listOf("", "../../x", "ref:a/b", "a?b=c").forEach {
                assertThat(
                    resolver.resolve(PlaybackRequest(it)),
                ).isEqualTo(PlaybackResult.Failure(PlaybackError.NotFound))
            }
            assertThat(server.requestCount).isEqualTo(0)
        }

    private fun json(
        code: Int,
        body: String,
    ) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    private fun MockWebServer.take(): RecordedRequest = takeRequest(5, TimeUnit.SECONDS)!!
}
