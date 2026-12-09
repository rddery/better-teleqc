package ca.betterteleqc.tv.feature.live

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class LiveTimeTest {
    @Test
    fun formatsIn24HourClockInQuebecTime() {
        assertThat(formatClock(Instant.parse("2026-12-09T20:30:00Z"))).isEqualTo("15:30")
        assertThat(formatClock(Instant.parse("2026-12-09T05:05:00Z"))).isEqualTo("00:05")
    }

    @Test
    fun usesDaylightSavingTimeInSummer() {
        assertThat(formatClock(Instant.parse("2026-07-01T00:00:00Z"))).isEqualTo("20:00")
    }

    @Test
    fun fallBackBoundaryRepeatsTheHour() {
        // 2026-11-01: clocks go from 02:00 EDT back to 01:00 EST.
        assertThat(formatClock(Instant.parse("2026-11-01T05:30:00Z"))).isEqualTo("01:30")
        assertThat(formatClock(Instant.parse("2026-11-01T06:30:00Z"))).isEqualTo("01:30")
        assertThat(formatClock(Instant.parse("2026-11-01T07:00:00Z"))).isEqualTo("02:00")
    }

    @Test
    fun springForwardBoundarySkipsTheHour() {
        // 2026-03-08: clocks go from 02:00 EST to 03:00 EDT.
        assertThat(formatClock(Instant.parse("2026-03-08T06:59:00Z"))).isEqualTo("01:59")
        assertThat(formatClock(Instant.parse("2026-03-08T07:00:00Z"))).isEqualTo("03:00")
    }

    @Test
    fun zoneCanBeOverridden() {
        assertThat(formatClock(Instant.parse("2026-12-09T20:30:00Z"), ZoneId.of("UTC"))).isEqualTo("20:30")
    }
}
