package ca.betterteleqc.tv.core.network.applicaster

import ca.betterteleqc.tv.core.model.DataError
import okhttp3.HttpUrl

/** Thrown by the network layer with the [DataError] the UI should show. */
class ApplicasterException(
    val error: DataError,
    cause: Throwable? = null,
) : Exception("Applicaster request failed: $error", cause)

/**
 * Fetches a feed body as text. Bodies are cached as text by core:data and parsed on read, so the cache survives
 * model changes. Throws [ApplicasterException]; never returns an error body.
 */
fun interface FeedFetcher {
    suspend fun fetch(url: HttpUrl): String
}
