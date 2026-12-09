package ca.betterteleqc.tv.core.network.applicaster

import ca.betterteleqc.tv.core.model.DataError
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * [FeedFetcher] over OkHttp. The status decides the outcome and the body of a non-2xx answer is never looked at:
 * the server can reply 500 `text/plain` (seasons of a film), which must not reach the JSON parser as content.
 */
class OkHttpFeedFetcher
    @Inject
    constructor(
        @ApplicasterHttp private val client: OkHttpClient,
    ) : FeedFetcher {
        override suspend fun fetch(url: HttpUrl): String =
            suspendCancellableCoroutine { continuation ->
                val call = client.newCall(Request.Builder().url(url).build())
                // Cancelling the call aborts the socket instead of leaving it to run to its timeout.
                continuation.invokeOnCancellation { call.cancel() }
                call.enqueue(
                    object : Callback {
                        override fun onFailure(
                            call: Call,
                            e: IOException,
                        ) = continuation.resumeWithException(ApplicasterException(DataError.Network, e))

                        override fun onResponse(
                            call: Call,
                            response: Response,
                        ) {
                            try {
                                continuation.resume(response.use(::bodyOrThrow))
                            } catch (e: ApplicasterException) {
                                continuation.resumeWithException(e)
                            }
                        }
                    },
                )
            }

        private fun bodyOrThrow(response: Response): String =
            when {
                response.isSuccessful ->
                    try {
                        response.body.string()
                    } catch (e: IOException) {
                        // Connection lost or timed out while the body was streaming.
                        throw ApplicasterException(DataError.Network, e)
                    }
                response.code == HTTP_NOT_FOUND -> throw ApplicasterException(DataError.NotFound)
                else -> throw ApplicasterException(DataError.Server(response.code))
            }

        private companion object {
            const val HTTP_NOT_FOUND = 404
        }
    }
