package ca.betterteleqc.tv.core.network.applicaster

import ca.betterteleqc.tv.core.network.TeleQcJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/**
 * The capture manifest (`_index.json`) of a fixture flavour directory: `tv` or `tv-movie`. Read from the source
 * tree (unit tests run in the module directory) because AGP drops files starting with `_` from test resources.
 */
class FixtureIndex(
    flavour: String,
) {
    private val directory = File("src/test/resources/$DIR/$flavour")
    private val root: JsonObject = TeleQcJson.parseToJsonElement(File(directory, "_index.json").readText()).jsonObject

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

    fun body(key: String): String = File(directory, "$key.json").readText()

    companion object {
        const val DIR = "fixtures/applicaster"
    }
}
