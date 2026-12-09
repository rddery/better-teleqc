package ca.betterteleqc.tv.core.network.applicaster

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Adds the headers the Applicaster API expects, and only on its own host: the client shares its connection pool
 * with other services (Brightcove, images) that must not receive them. Redirects keep the original request's
 * headers, so a 302 within the API (`product-set/grid` → `pages/{id}/blocks/{id}`) still carries them.
 */
class ApplicasterHeaders(
    private val urls: ApplicasterUrls,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.host != urls.base.host) return chain.proceed(request)
        return chain.proceed(
            request
                .newBuilder()
                .header(PLATFORM, PLATFORM_VALUE)
                .header(LANGUAGE_LOCALE, LANGUAGE_LOCALE_VALUE)
                .build(),
        )
    }

    companion object {
        const val PLATFORM = "platform"

        /** The server ignores the value; the `/tv/` route flavour is what selects TV image sizes. */
        const val PLATFORM_VALUE = "amazon"
        const val LANGUAGE_LOCALE = "languageLocale"
        const val LANGUAGE_LOCALE_VALUE = "fr-CA"
    }
}
