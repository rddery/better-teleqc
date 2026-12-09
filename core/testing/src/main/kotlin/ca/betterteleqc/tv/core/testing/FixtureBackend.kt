package ca.betterteleqc.tv.core.testing

import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.network.TeleQcJson
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterException
import ca.betterteleqc.tv.core.network.applicaster.FeedFetcher
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * Captured Applicaster responses live in `core/network/src/test/resources/fixtures/applicaster/`; a module that
 * uses [FixtureBackend] adds that directory to its test resources
 * (`android { sourceSets.named("test") { resources.srcDir("../../core/network/src/test/resources") } }`).
 */
const val FIXTURES = "fixtures/applicaster"

fun fixture(path: String): String = Fixtures.read("$FIXTURES/$path")

/**
 * Serves the captured Applicaster responses by URL, using the `capture-manifest.json` written by
 * tools/capture_fixtures.py (route URL → status and fixture file). Unknown URLs answer 404, like a block the
 * capture did not follow. [failing] URLs answer with the given error; [requests] records every fetch.
 */
class FixtureBackend : FeedFetcher {
    private val routes = mutableMapOf<String, Pair<Int, String>>()
    val requests = mutableListOf<HttpUrl>()

    /** URLs answered with a body (failed requests are never cached, so they are retried). */
    val served = mutableListOf<HttpUrl>()
    val failing = mutableMapOf<String, DataError>()
    var offline = false

    init {
        listOf("tv", "tv-movie").forEach { dir ->
            val index = TeleQcJson.parseToJsonElement(fixture("$dir/capture-manifest.json")).jsonObject
            index.getValue("routes").jsonObject.forEach { (name, route) ->
                val obj = route.jsonObject
                val url =
                    obj
                        .getValue("url")
                        .jsonPrimitive.content
                        .toHttpUrl()
                        .toString()
                val status = obj.getValue("status").jsonPrimitive.int
                routes[url] = status to "$dir/$name.${if (status == HTTP_OK) "json" else "txt"}"
            }
        }
    }

    override suspend fun fetch(url: HttpUrl): String {
        requests += url
        val key = url.toString()
        val route = routes[key]
        val error =
            when {
                offline -> DataError.Network
                key in failing -> failing.getValue(key)
                route == null -> DataError.NotFound
                route.first != HTTP_OK -> DataError.Server(route.first)
                else -> null
            }
        if (error != null) throw ApplicasterException(error)
        served += url
        return fixture(checkNotNull(route).second)
    }

    fun requested(fragment: String): Int = requests.count { it.toString().contains(fragment) }

    private companion object {
        const val HTTP_OK = 200
    }
}
