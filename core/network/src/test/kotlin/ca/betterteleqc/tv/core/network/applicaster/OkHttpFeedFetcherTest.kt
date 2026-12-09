package ca.betterteleqc.tv.core.network.applicaster

import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.network.USER_AGENT
import ca.betterteleqc.tv.core.network.teleQcOkHttpClient
import ca.betterteleqc.tv.core.testing.Fixtures
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class OkHttpFeedFetcherTest {
    private val server = MockWebServer()
    private lateinit var urls: ApplicasterUrls
    private lateinit var client: OkHttpClient
    private lateinit var fetcher: OkHttpFeedFetcher

    @Before
    fun setUp() {
        server.start()
        urls = ApplicasterUrls(base = server.url("/api/applicaster/v1/"))
        client = ApplicasterModule.client(teleQcOkHttpClient(), urls)
        fetcher = OkHttpFeedFetcher(client)
    }

    @After
    fun tearDown() = server.close()

    private fun reply(
        code: Int,
        text: String,
        type: String = "application/json",
    ) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", type)
        .body(text)
        .build()

    private fun take(): RecordedRequest = server.takeRequest(5, TimeUnit.SECONDS)!!

    private suspend fun failureOf(
        url: HttpUrl = urls.home(),
        using: OkHttpFeedFetcher = fetcher,
    ): ApplicasterException =
        try {
            using.fetch(url)
            throw AssertionError("expected ApplicasterException")
        } catch (e: ApplicasterException) {
            e
        }

    @Test
    fun returnsTheBodyOn200AndSendsHeaders() =
        runTest {
            val home = Fixtures.read("fixtures/applicaster/tv/home.json")
            server.enqueue(reply(200, home))

            assertThat(fetcher.fetch(urls.home())).isEqualTo(home)

            val request = take()
            assertThat(request.url.encodedPath).isEqualTo("/api/applicaster/v1/tv/pages/home")
            assertThat(request.headers["platform"]).isEqualTo("amazon")
            assertThat(request.headers["languageLocale"]).isEqualTo("fr-CA")
            assertThat(request.headers["User-Agent"]).isEqualTo(USER_AGENT)
        }

    @Test
    fun otherHostsDoNotGetApplicasterHeaders() =
        runTest {
            server.enqueue(reply(200, "{}"))
            // Same server, but another host name than the one `urls` is built on.
            val other =
                urls
                    .home()
                    .newBuilder()
                    .host("127.0.0.1")
                    .build()
            assertThat(other.host).isNotEqualTo(urls.base.host)

            fetcher.fetch(other)

            val request = take()
            assertThat(request.headers["platform"]).isNull()
            assertThat(request.headers["languageLocale"]).isNull()
            assertThat(request.headers["User-Agent"]).isEqualTo(USER_AGENT)
        }

    @Test
    fun redirectKeepsTheHeaders() =
        runTest {
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(302)
                    .addHeader("Location", "/api/applicaster/v1/tv/pages/207/blocks/20?slug=x")
                    .build(),
            )
            server.enqueue(reply(200, """{"entry":[]}"""))

            assertThat(fetcher.fetch(urls.productSet("x"))).isEqualTo("""{"entry":[]}""")

            take()
            val redirected = take()
            assertThat(redirected.url.encodedPath).isEqualTo("/api/applicaster/v1/tv/pages/207/blocks/20")
            assertThat(redirected.headers["platform"]).isEqualTo("amazon")
            assertThat(redirected.headers["languageLocale"]).isEqualTo("fr-CA")
        }

    @Test
    fun notFoundIsNotFound() =
        runTest {
            server.enqueue(reply(404, """{"error":"nope"}"""))

            assertThat(failureOf().error).isEqualTo(DataError.NotFound)
        }

    @Test
    fun serverErrorWithATextBodyIsServerAndTheBodyIsIgnored() =
        runTest {
            val text = Fixtures.read("fixtures/applicaster/tv-movie/product-season-1-episodes.txt")
            server.enqueue(reply(500, text, "text/plain; charset=utf-8"))

            assertThat(failureOf(urls.seasonEpisodes("film", 1)).error).isEqualTo(DataError.Server(500))
        }

    @Test
    fun serviceUnavailableIsServer() =
        runTest {
            server.enqueue(reply(503, ""))

            assertThat(failureOf().error).isEqualTo(DataError.Server(503))
        }

    @Test
    fun stalledBodyTimesOutAsNetworkError() =
        runTest {
            val quick = teleQcOkHttpClient().newBuilder().readTimeout(300, TimeUnit.MILLISECONDS).build()
            val quickFetcher = OkHttpFeedFetcher(ApplicasterModule.client(quick, urls))
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .body("x".repeat(BIG_BODY))
                    .onResponseBody(SocketEffect.Stall)
                    .build(),
            )

            val failure = failureOf(using = quickFetcher)

            assertThat(failure.error).isEqualTo(DataError.Network)
            assertThat(failure.cause).isNotNull()
        }

    @Test
    fun refusedConnectionIsNetworkError() =
        runTest {
            val url = urls.home()
            server.close()

            val failure = failureOf(url)

            assertThat(failure.error).isEqualTo(DataError.Network)
            assertThat(failure.cause).isNotNull()
        }

    @Test
    fun cancellingTheCoroutineCancelsTheCall() =
        runTest {
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .body("{}")
                    .onRequestStart(SocketEffect.Stall)
                    .build(),
            )
            val job = async(Dispatchers.IO, start = CoroutineStart.UNDISPATCHED) { fetcher.fetch(urls.home()) }
            take()

            // Real time: runTest's virtual clock would fire the timeout while the I/O thread is still working.
            withContext(Dispatchers.Default) {
                withTimeout(CANCEL_TIMEOUT_MS) {
                    job.cancelAndJoin()
                    while (client.dispatcher.runningCallsCount() > 0) delay(POLL_MS)
                }
            }

            assertThat(job.isCancelled).isTrue()
            assertThat(client.dispatcher.runningCallsCount()).isEqualTo(0)
        }

    @Test
    fun moduleBuildsAClientWithHeadersOnTopOfTheSharedOne() {
        val shared: OkHttpClient = teleQcOkHttpClient()

        val derived = ApplicasterModule.client(shared, ApplicasterModule.urls())

        assertThat(derived.connectionPool).isSameInstanceAs(shared.connectionPool)
        assertThat(derived.interceptors).hasSize(shared.interceptors.size + 1)
        assertThat(derived.interceptors.last()).isInstanceOf(ApplicasterHeaders::class.java)
        assertThat(ApplicasterModule.urls().base.toString()).isEqualTo(ApplicasterUrls.DEFAULT_BASE_URL)
    }

    private companion object {
        const val BIG_BODY = 1_000_000
        const val CANCEL_TIMEOUT_MS = 5_000L
        const val POLL_MS = 10L
    }
}
