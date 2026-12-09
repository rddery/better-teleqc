package ca.betterteleqc.tv.core.data.local

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/** The exported schema is the migration baseline: it must be committed and describe the three tables. */
class SchemaTest {
    @Test
    fun `version 1 schema is exported with all tables and indices`() {
        val file = File("schemas/${TeleQcDatabase::class.java.name}/1.json")

        assertThat(file.exists()).isTrue()
        val text = file.readText()
        val expected =
            listOf(
                "feed_cache",
                "playback_progress",
                "favorite",
                "index_playback_progress_updated_at_ms",
                "index_favorite_added_at_ms",
            )
        expected.forEach { assertThat(text).contains(it) }
    }
}
