package ca.betterteleqc.tv.core.network.applicaster

import ca.betterteleqc.tv.core.network.TeleQcJson
import ca.betterteleqc.tv.core.testing.Fixtures
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The capture manifest (`capture-manifest.json`, written by tools/capture_fixtures.py) of `tv` or `tv-movie`. */
class FixtureIndex(
    flavour: String,
) {
    private val directory = "$DIR/$flavour"
    private val root: JsonObject = TeleQcJson.parseToJsonElement(Fixtures.read("$directory/$MANIFEST")).jsonObject

    /** Route keys, which are also the fixture path without extension (`blocks/home-350`). */
    val routes: Set<String> = root.getValue("routes").jsonObject.keys

    private fun route(key: String): JsonObject =
        root
            .getValue("routes")
            .jsonObject
            .getValue(key)
            .jsonObject

    fun url(key: String): String = route(key).getValue("url").jsonPrimitive.content

    /** Entries the fixture really holds: `entries_kept` when the capture was trimmed, else `entries`. */
    fun entryCount(key: String): Int = (route(key)["entries_kept"] ?: route(key).getValue("entries")).jsonPrimitive.int

    fun slug(sample: String): String =
        root
            .getValue("samples")
            .jsonObject
            .getValue(sample)
            .jsonPrimitive.content

    fun body(key: String): String = Fixtures.read("$directory/$key.json")

    companion object {
        const val DIR = "fixtures/applicaster"
        const val MANIFEST = "capture-manifest.json"
    }
}
