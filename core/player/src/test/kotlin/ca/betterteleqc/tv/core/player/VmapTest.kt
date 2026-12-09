package ca.betterteleqc.tv.core.player

import ca.betterteleqc.tv.core.player.brightcove.AdBreak
import ca.betterteleqc.tv.core.player.brightcove.Vmap
import ca.betterteleqc.tv.core.testing.Fixtures
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VmapTest {
    @Test
    fun readsContentUriAndAdBreaks() {
        val session = Vmap.parse(Fixtures.read("fixtures/brightcove/vmap-synthetic.xml").reader())!!
        assertThat(session.contentUri)
            .isEqualTo("https://ssai.api.brightcove.com/playback/v1/accounts/6150020952001/session/TEST/master.m3u8")
        assertThat(session.adBreaks).containsExactly(AdBreak(0, 45_500), AdBreak(750_500, 0)).inOrder()
    }

    @Test
    fun documentWithoutContentUriGivesNull() {
        assertThat(Vmap.parse("""<vmap:VMAP xmlns:vmap="x" version="1.0"/>""".reader())).isNull()
    }

    @Test
    fun offsets() {
        assertThat(Vmap.offsetMs("start")).isEqualTo(0)
        assertThat(Vmap.offsetMs("01:02:03.250")).isEqualTo(3_723_250)
        assertThat(Vmap.offsetMs("end")).isNull()
        assertThat(Vmap.offsetMs("50%")).isNull()
    }
}
