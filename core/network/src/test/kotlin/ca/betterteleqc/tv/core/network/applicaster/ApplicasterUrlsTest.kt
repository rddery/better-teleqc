package ca.betterteleqc.tv.core.network.applicaster

import ca.betterteleqc.tv.core.model.LiveChannel
import com.google.common.truth.Truth.assertThat
import okhttp3.HttpUrl
import org.junit.Test

class ApplicasterUrlsTest {
    private val urls = ApplicasterUrls()
    private val tv = FixtureIndex("tv")
    private val movie = FixtureIndex("tv-movie")

    private fun assertRoute(
        index: FixtureIndex,
        key: String,
        actual: HttpUrl,
    ) = assertThat(actual.toString()).isEqualTo(index.url(key))

    @Test
    fun routesMatchTheRecordedUrlsOfTheSeries() {
        val series = tv.slug("series")
        val section = tv.slug("section")
        val collection = tv.slug("collection")
        assertRoute(tv, "home", urls.home())
        assertRoute(tv, "home-promotional-banner", urls.homeHero())
        assertRoute(tv, "parcourir", urls.browse())
        assertRoute(tv, "search", urls.search("passe"))
        assertRoute(tv, "showcase", urls.showcase(section))
        assertRoute(tv, "showcase-banner", urls.showcaseBanner(section))
        assertRoute(tv, "showcase-product-sets", urls.showcaseTabs(section))
        assertRoute(tv, "product-set-grid", urls.productSet(collection))
        assertRoute(tv, "product-banner", urls.productBanner(series))
        assertRoute(tv, "product-informations", urls.productInformation(series))
        assertRoute(tv, "product-recommendations", urls.productRecommendations(series))
        assertRoute(tv, "product-season-1-episodes", urls.seasonEpisodes(series, 1))
        assertRoute(tv, "product-seasons", urls.productSeasons(series))
        assertRoute(tv, "schedule-telequebec", urls.schedule(LiveChannel.TeleQuebec))
        assertRoute(tv, "schedule-jeunesse", urls.schedule(LiveChannel.Jeunesse))
    }

    @Test
    fun routesMatchTheRecordedUrlsOfTheFilm() {
        val film = movie.slug("series")
        assertRoute(movie, "product-banner", urls.productBanner(film))
        assertRoute(movie, "product-informations", urls.productInformation(film))
        assertRoute(movie, "product-season-1-episodes", urls.seasonEpisodes(film, 1))
        assertRoute(movie, "product-seasons", urls.productSeasons(film))
    }

    @Test
    fun slugsAndQueriesAreEncodedAndRoundTrip() {
        val tricky = "été & fête +100%"
        val url = urls.search(tricky)

        assertThat(url.queryParameter("q")).isEqualTo(tricky)
        assertThat(url.encodedQuery).doesNotContain(" ")
        assertThat(url.encodedQuery).doesNotContain("&")
        assertThat(url.encodedQuery).doesNotContain("é")
        assertThat(urls.productBanner("a b&c").queryParameter("rootProductSlug")).isEqualTo("a b&c")
        assertThat(urls.showcase("é").queryParameterNames).containsExactly("slug")
        assertThat(urls.productInformation("x y").encodedQuery).isEqualTo("rootProductSlug=x%20y")
    }

    @Test
    fun feedAcceptsUrlsFoundInFixtures() {
        val homeBody = tv.body("home")
        val feedUrls = Regex("""feed_url":\s*"([^"]+)"""").findAll(homeBody).map { it.groupValues[1] }.toList()
        assertThat(feedUrls).hasSize(17)
        // The CMS leaves a dangling "?" on block URLs.
        assertThat(feedUrls.any { it.endsWith("?") }).isTrue()
        feedUrls.forEach { assertThat(urls.feed(it)).isNotNull() }

        val next = "https://api.pc-cms.tele.quebec/api/applicaster/v1/tv/pages/207/blocks/20?limit=20&page=2&slug=x"
        assertThat(urls.feed(next)?.queryParameter("page")).isEqualTo("2")
        val playNext = "https://api.pc-cms.tele.quebec/api/applicaster/v1/tv/vod-play-next/31804"
        assertThat(urls.feed(playNext)).isNotNull()
        val trailer = "https://api.pc-cms.tele.quebec/api/applicaster/v1/tv/trailers/32889"
        assertThat(urls.feed(trailer)).isNotNull()
    }

    @Test
    fun feedRejectsAnythingOutsideTheApi() {
        assertThat(urls.feed(null)).isNull()
        assertThat(urls.feed("not a url")).isNull()
        assertThat(urls.feed("")).isNull()
        assertThat(urls.feed("http://api.pc-cms.tele.quebec/api/applicaster/v1/tv/pages/home")).isNull()
        assertThat(urls.feed("https://evil.example/api/applicaster/v1/tv/pages/home")).isNull()
        assertThat(urls.feed("https://api.pc-cms.tele.quebec/imageproxy/x.jpg")).isNull()
        assertThat(urls.feed("https://api.pc-cms.tele.quebec:8443/api/applicaster/v1/tv/pages/home")).isNull()
    }
}
