package ca.betterteleqc.tv.core.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Rewrites the CMS image proxy URLs (`…/imageproxy/pipeline?quality=…&url=…&operations=[extract, resize]&timestamp=…`)
 * so a card downloads an image of the size it displays, not the 1920 px original.
 */
object ImageProxy {
    private const val PIPELINE = "/imageproxy/pipeline"
    private const val OPERATIONS = "operations="
    private const val RESIZE = "resize"

    fun isProxy(url: String): Boolean = url.contains('?') && url.substringBefore('?').endsWith(PIPELINE)

    /**
     * [url] with its `resize` operation set to [width] x [height] (one is appended when there is none).
     * Anything that is not a proxy URL with well-formed operations is returned unchanged.
     */
    fun resized(
        url: String,
        width: Int,
        height: Int,
    ): String {
        val params = if (isProxy(url)) url.substringAfter('?').split('&') else return url
        val index = params.indexOfFirst { it.startsWith(OPERATIONS) }
        val operations = params.getOrNull(index)?.let { parseOperations(it.removePrefix(OPERATIONS)) }
        return if (operations == null) {
            url
        } else {
            val resize = resizeOperation(width, height)
            val rewritten =
                JsonArray(
                    if (operations.any(::isResize)) {
                        operations.map { if (isResize(it)) resize else it }
                    } else {
                        operations + resize
                    },
                )
            val json = Json.encodeToString(JsonElement.serializer(), rewritten)
            val encoded = URLEncoder.encode(json, "UTF-8").replace("+", "%20")
            val query = params.toMutableList().apply { set(index, OPERATIONS + encoded) }.joinToString("&")
            url.substringBefore('?') + "?" + query
        }
    }

    private fun parseOperations(raw: String): List<JsonElement>? =
        runCatching {
            val parsed = Json.parseToJsonElement(URLDecoder.decode(raw, "UTF-8"))
            (parsed as? JsonArray)?.takeIf { array -> array.all { it is JsonObject } }?.toList()
        }.getOrNull()

    private fun isResize(operation: JsonElement): Boolean =
        ((operation as? JsonObject)?.get("operation") as? JsonPrimitive)?.content == RESIZE

    private fun resizeOperation(
        width: Int,
        height: Int,
    ) = JsonObject(
        mapOf(
            "params" to JsonObject(mapOf("width" to JsonPrimitive(width), "height" to JsonPrimitive(height))),
            "operation" to JsonPrimitive(RESIZE),
        ),
    )
}

/**
 * URL of the [ratio] image to load for a slot [widthPx] wide: the smallest rendition at least that wide (else the
 * largest), re-sized through the image proxy when it is wider than needed. Never upsizes. Null without that ratio.
 */
fun Artwork.url(
    ratio: AspectRatio,
    widthPx: Int,
): String? {
    val images = renditions[ratio]?.sortedBy { it.width }.orEmpty()
    val image = images.firstOrNull { it.width >= widthPx } ?: images.lastOrNull()
    val height = Math.round(widthPx.toDouble() * ratio.height / ratio.width).toInt()
    return when {
        image == null -> null
        image.width <= widthPx -> image.url
        else -> ImageProxy.resized(image.url, widthPx, height)
    }
}
