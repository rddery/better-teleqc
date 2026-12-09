package ca.betterteleqc.tv.core.model

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.net.URLDecoder

class ImageProxyTest {
    private val base = "https://api.pc-cms.tele.quebec/imageproxy/pipeline?quality=75&url="
    private val original =
        "https%3A%2F%2Fs3.ca-central-1.amazonaws.com%2Ftelequebec-asterix-mogador-production%2FPhotosTest%2F" +
            "P0000338899_Unique_16x9_AvecLogoSansMarque.jpg"
    private val extractOp =
        "%7B%22params%22%3A%7B%22width%22%3A1920%2C%22left%22%3A0%2C%22top%22%3A0%2C%22height%22%3A1080%7D%2C" +
            "%22operation%22%3A%22extract%22%7D"
    private val resizeOp =
        "%7B%22params%22%3A%7B%22width%22%3A400%2C%22height%22%3A225%7D%2C%22operation%22%3A%22resize%22%7D"
    private val withResize = "$base$original&operations=%5B$extractOp%2C$resizeOp%5D&timestamp=1792505728"
    private val withoutResize = "$base$original&operations=%5B$extractOp%5D&timestamp=1792505728"

    private fun operations(url: String): JsonArray {
        val raw = url.substringAfter("operations=").substringBefore('&')
        return Json.parseToJsonElement(URLDecoder.decode(raw, "UTF-8")).jsonArray
    }

    private fun resize(url: String): JsonObject =
        operations(url)
            .map { it.jsonObject }
            .single { it["operation"]!!.jsonPrimitive.content == "resize" }["params"]!!
            .jsonObject

    @Test
    fun `resize operation is replaced and everything else is kept`() {
        val result = ImageProxy.resized(withResize, 300, 169)

        val expected = withResize.replace("%3A400%2C%22height%22%3A225", "%3A300%2C%22height%22%3A169")
        assertThat(result).isEqualTo(expected)
        assertThat(resize(result)["width"]!!.jsonPrimitive.content).isEqualTo("300")
        assertThat(resize(result)["height"]!!.jsonPrimitive.content).isEqualTo("169")
        assertThat(operations(result)).hasSize(2)
        assertThat(result).contains("quality=75&url=$original&operations=")
        assertThat(result).endsWith("&timestamp=1792505728")
    }

    @Test
    fun `same size round trips byte for byte`() {
        assertThat(ImageProxy.resized(withResize, 400, 225)).isEqualTo(withResize)
    }

    @Test
    fun `resize is appended when missing`() {
        val result = ImageProxy.resized(withoutResize, 300, 169)

        assertThat(operations(result)).hasSize(2)
        assertThat(operations(result)[0].jsonObject["operation"]!!.jsonPrimitive.content).isEqualTo("extract")
        assertThat(resize(result)["width"]!!.jsonPrimitive.content).isEqualTo("300")
    }

    @Test
    fun `non proxy urls are unchanged`() {
        val logo = "https://api.pc-cms.tele.quebec/images/applicaster/brands/jeunesse.png"
        assertThat(ImageProxy.resized(logo, 100, 100)).isEqualTo(logo)
        assertThat(ImageProxy.isProxy(logo)).isFalse()
        val noQuery = "https://api.pc-cms.tele.quebec/imageproxy/pipeline"
        assertThat(ImageProxy.resized(noQuery, 100, 100)).isEqualTo(noQuery)
    }

    @Test
    fun `proxy url without operations is unchanged`() {
        val url = "$base$original&timestamp=1"
        assertThat(ImageProxy.resized(url, 100, 100)).isEqualTo(url)
    }

    @Test
    fun `malformed operations are unchanged`() {
        val notJson = "$base$original&operations=%5Bnope&timestamp=1"
        val notArray = "$base$original&operations=%7B%7D&timestamp=1"
        val notObjects = "$base$original&operations=%5B1%2C2%5D&timestamp=1"
        listOf(notJson, notArray, notObjects).forEach { assertThat(ImageProxy.resized(it, 100, 100)).isEqualTo(it) }
    }

    @Test
    fun `selects the smallest rendition that is wide enough and resizes it`() {
        val artwork = artwork(Image(withResize, 400, 225), Image(withoutResize, 1920, 1080))

        val url = artwork.url(AspectRatio.Landscape, 300)

        assertThat(resize(url!!)["width"]!!.jsonPrimitive.content).isEqualTo("300")
        assertThat(resize(url)["height"]!!.jsonPrimitive.content).isEqualTo("169")
        assertThat(url).startsWith(base)
    }

    @Test
    fun `renditions listed in any order and exact match returned as is`() {
        val artwork = artwork(Image(withoutResize, 1920, 1080), Image(withResize, 400, 225))

        assertThat(artwork.url(AspectRatio.Landscape, 400)).isEqualTo(withResize)
    }

    @Test
    fun `wider slot picks the next rendition and resizes it`() {
        val artwork = artwork(Image(withResize, 400, 225), Image(withoutResize, 1920, 1080))

        val url = artwork.url(AspectRatio.Landscape, 1000)!!

        assertThat(resize(url)["width"]!!.jsonPrimitive.content).isEqualTo("1000")
        assertThat(resize(url)["height"]!!.jsonPrimitive.content).isEqualTo("563")
    }

    @Test
    fun `never upsizes beyond the largest rendition`() {
        val artwork = artwork(Image(withResize, 400, 225))

        assertThat(artwork.url(AspectRatio.Landscape, 1920)).isEqualTo(withResize)
    }

    @Test
    fun `non proxy rendition wider than needed is returned as is`() {
        val plain = "https://example.com/a.jpg"
        assertThat(artwork(Image(plain, 1920, 1080)).url(AspectRatio.Landscape, 300)).isEqualTo(plain)
    }

    @Test
    fun `poster height follows the ratio`() {
        val artwork = Artwork(mapOf(AspectRatio.Poster to listOf(Image(withoutResize, 800, 1200))))

        val url = artwork.url(AspectRatio.Poster, 200)!!

        assertThat(resize(url)["height"]!!.jsonPrimitive.content).isEqualTo("300")
    }

    @Test
    fun `null when the ratio has no rendition`() {
        assertThat(artwork(Image(withResize, 400, 225)).url(AspectRatio.Poster, 300)).isNull()
        assertThat(Artwork.None.url(AspectRatio.Landscape, 300)).isNull()
        assertThat(Artwork(mapOf(AspectRatio.Landscape to emptyList())).url(AspectRatio.Landscape, 300)).isNull()
    }

    private fun artwork(vararg images: Image) = Artwork(mapOf(AspectRatio.Landscape to images.toList()))
}
