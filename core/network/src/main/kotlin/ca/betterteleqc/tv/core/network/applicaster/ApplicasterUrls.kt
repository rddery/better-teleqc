package ca.betterteleqc.tv.core.network.applicaster

import ca.betterteleqc.tv.core.model.LiveChannel
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Routes of the Applicaster v1 API (tv flavour). The CMS also hands out absolute URLs (`feed_url`, `next`,
 * `play_next_feed_url`, `trailer_feed_url`); [feed] accepts them only on the API's own host and path, so a
 * tampered or mistaken feed can't make the app send requests elsewhere.
 */
@Suppress("TooManyFunctions") // One function per route: a route table, not a class doing many things.
class ApplicasterUrls(
    val base: HttpUrl = DEFAULT_BASE_URL.toHttpUrl(),
) {
    fun home(): HttpUrl = tv("pages", "home")

    fun homeHero(): HttpUrl = tv("pages", "home", "promotional-banner")

    fun browse(): HttpUrl = tv("pages", "parcourir")

    fun showcase(slug: String): HttpUrl = tv("pages", "showcase").query("slug", slug)

    fun showcaseBanner(slug: String): HttpUrl = tv("pages", "showcase", "banner").query("slug", slug)

    fun showcaseTabs(slug: String): HttpUrl = tv("pages", "showcase", "product-sets").query("slug", slug)

    /** First page of a collection grid; it redirects (302) to `pages/{id}/blocks/{id}?slug=`. */
    fun productSet(slug: String): HttpUrl = tv("pages", "product-set", "grid").query("slug", slug)

    fun productBanner(slug: String): HttpUrl = tv("pages", "product", "banner").query(PRODUCT, slug)

    fun productInformation(slug: String): HttpUrl = tv("pages", "product", "informations").query(PRODUCT, slug)

    fun productRecommendations(slug: String): HttpUrl = tv("pages", "product", "recommendations").query(PRODUCT, slug)

    /** Note: no `tv/pages/` prefix on this route. Empty for films. */
    fun productSeasons(slug: String): HttpUrl = path("product", "seasons").query(PRODUCT, slug)

    /** Never call for a film: the server answers 500 text/plain. */
    fun seasonEpisodes(
        slug: String,
        season: Int,
    ): HttpUrl = tv("pages", "product", "seasons", season.toString(), "episodes").query(PRODUCT, slug)

    fun search(query: String): HttpUrl = tv("search").query("q", query)

    fun schedule(channel: LiveChannel): HttpUrl = path("schedule", channel.scheduleSlug)

    /** An absolute URL taken from a feed, or null if it is not an https URL under [base]. */
    fun feed(url: String?): HttpUrl? {
        val parsed = url?.toHttpUrlOrNull() ?: return null
        val sameOrigin = parsed.isHttps && parsed.host == base.host && parsed.port == base.port
        return parsed.takeIf { sameOrigin && it.encodedPath.startsWith(base.encodedPath) }
    }

    private fun tv(vararg segments: String): HttpUrl = path(FLAVOUR, *segments)

    private fun path(vararg segments: String): HttpUrl =
        base
            .newBuilder()
            .apply { segments.forEach { addPathSegment(it) } }
            .build()

    private fun HttpUrl.query(
        name: String,
        value: String,
    ): HttpUrl = newBuilder().addQueryParameter(name, value).build()

    companion object {
        const val DEFAULT_BASE_URL = "https://api.pc-cms.tele.quebec/api/applicaster/v1/"
        private const val FLAVOUR = "tv"
        private const val PRODUCT = "rootProductSlug"
    }
}
