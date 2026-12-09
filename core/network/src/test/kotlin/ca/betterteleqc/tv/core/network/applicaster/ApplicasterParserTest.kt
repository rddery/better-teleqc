package ca.betterteleqc.tv.core.network.applicaster

import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.network.TeleQcJson
import ca.betterteleqc.tv.core.testing.Fixtures
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class ApplicasterParserTest {
    private val parser = ApplicasterParser(TeleQcJson)

    private fun parsedEntryCount(
        index: FixtureIndex,
        key: String,
    ): Int {
        val body = index.body(key)
        val name = key.substringAfterLast('/')
        return when {
            !key.contains('/') && name in PAGES -> parser.page(body).entry.size
            name.endsWith("-informations") -> parser.information(body).entry.size
            else -> parser.feed(body).entry.size
        }
    }

    @Test
    fun everyCapturedFixtureParsesWithTheRightDecoderAndKeepsItsEntries() {
        listOf("tv", "tv-movie").forEach { flavour ->
            val index = FixtureIndex(flavour)
            val onDisk = fixtureKeys(flavour)
            // The film's 500 body is a .txt fixture: indexed, but not JSON.
            val expected = index.routes.filterNot { it == "product-season-1-episodes" && flavour == "tv-movie" }
            // Walking the directory catches fixtures missing from the manifest and the other way round.
            assertThat(onDisk).containsExactlyElementsIn(expected)
            onDisk.forEach { key ->
                assertThat(parsedEntryCount(index, key)).isEqualTo(index.entryCount(key))
            }
        }
    }

    @Test
    fun homeHasSeventeenBlocksWithFeedUrlsAndPresets() {
        val home = parser.page(FixtureIndex("tv").body("home"))

        assertThat(home.entry).hasSize(17)
        assertThat(home.entry.map { it.feedUrl }).containsNoneIn(listOf(null))
        assertThat(home.entry.map { it.presetName }).containsNoneIn(listOf(null))
        assertThat(home.entry.first().presetName).isEqualTo("strip_portrait")
    }

    @Test
    fun gridHasANextLink() {
        val grid = parser.feed(FixtureIndex("tv").body("product-set-grid"))

        assertThat(grid.next).contains("page=2")
    }

    @Test
    fun entryWithAWrongTypeIsSkippedAndSiblingsSurvive() {
        val body =
            """
            {"entry":[
              {"id":"a","extensions":{"season_number":"abc"}},
              {"id":"b","extensions":5},
              {"id":"c","extensions":{"season_number":2}}
            ]}
            """.trimIndent()

        val ids = parser.feed(body).entry.map { it.id }

        assertThat(ids).containsExactly("c")
    }

    @Test
    fun unknownKeysAreIgnored() {
        val body = """{"surprise":1,"entry":[{"id":"a","new_field":{"x":[1]},"extensions":{"slug":"s","nope":true}}]}"""

        val entry = parser.feed(body).entry.single()

        assertThat(entry.extensions.slug).isEqualTo("s")
    }

    @Test
    fun nonJsonBodyIsAParseError() {
        val text = Fixtures.read("fixtures/applicaster/tv-movie/product-season-1-episodes.txt")

        val e = assertThrows(ApplicasterException::class.java) { parser.feed(text) }

        assertThat(e.error).isEqualTo(DataError.Parse)
    }

    @Test
    fun arrayRootIsAParseErrorForEveryDecoder() {
        val decoders: List<(String) -> Any> = listOf(parser::page, parser::feed, parser::information)
        decoders.forEach { decode ->
            val e = assertThrows(ApplicasterException::class.java) { check(decode("[]") != Unit) }
            assertThat(e.error).isEqualTo(DataError.Parse)
        }
    }

    private fun fixtureKeys(flavour: String): Set<String> {
        val root = File("src/test/resources/${FixtureIndex.DIR}/$flavour")
        return root
            .walkTopDown()
            .filter { it.isFile && it.extension == "json" && it.name != FixtureIndex.MANIFEST }
            .map { it.relativeTo(root).invariantSeparatorsPath.removeSuffix(".json") }
            .toSet()
    }

    private companion object {
        val PAGES = setOf("home", "parcourir", "showcase")
    }
}
