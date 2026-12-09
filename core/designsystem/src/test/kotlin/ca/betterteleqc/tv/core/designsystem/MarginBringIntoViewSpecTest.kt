package ca.betterteleqc.tv.core.designsystem

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MarginBringIntoViewSpecTest {
    private val spec = MarginBringIntoViewSpec(margin = 30f)

    @Test
    fun anElementWellInsideDoesNotScroll() {
        assertThat(spec.calculateScrollDistance(offset = 100f, size = 200f, containerSize = 1000f)).isEqualTo(0f)
    }

    @Test
    fun anElementPastTheEndStopsAMarginBeforeIt() {
        // Ends at 1050: scroll 80 so it ends at 970.
        assertThat(spec.calculateScrollDistance(offset = 850f, size = 200f, containerSize = 1000f)).isEqualTo(80f)
    }

    @Test
    fun anElementBeforeTheStartStopsAMarginAfterIt() {
        assertThat(spec.calculateScrollDistance(offset = -50f, size = 200f, containerSize = 1000f)).isEqualTo(-80f)
    }

    @Test
    fun anElementTouchingTheEdgeStillGetsItsMargin() {
        assertThat(spec.calculateScrollDistance(offset = 800f, size = 200f, containerSize = 1000f)).isEqualTo(30f)
    }

    @Test
    fun anElementNearlyAsLargeAsTheListIsCentred() {
        // 20 px of room: 10 on each side.
        assertThat(spec.calculateScrollDistance(offset = 50f, size = 980f, containerSize = 1000f)).isEqualTo(40f)
    }

    @Test
    fun anElementLargerThanTheListShowsItsLeadingEdge() {
        assertThat(spec.calculateScrollDistance(offset = 300f, size = 1500f, containerSize = 1000f)).isEqualTo(300f)
    }
}
