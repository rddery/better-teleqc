package ca.betterteleqc.tv.core.network.applicaster

import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.DataException
import okhttp3.HttpUrl

/** Thrown by the network layer with the [DataError] the UI should show; screens catch it as [DataException]. */
class ApplicasterException(
    error: DataError,
    cause: Throwable? = null,
) : DataException(error, cause)

/**
 * Fetches a feed body as text. Bodies are cached as text by core:data and parsed on read, so the cache survives
 * model changes. Throws [ApplicasterException]; never returns an error body.
 */
fun interface FeedFetcher {
    suspend fun fetch(url: HttpUrl): String
}
