package ca.betterteleqc.tv.feature.live

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The schedule is published in Québec time whatever the zone of the device. */
internal val ScheduleZone: ZoneId = ZoneId.of("America/Toronto")

private val ClockFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.CANADA_FRENCH)

/** "20:30": 24 h clock in Québec time, daylight saving included. */
internal fun formatClock(
    instant: Instant,
    zone: ZoneId = ScheduleZone,
): String = ClockFormat.format(instant.atZone(zone))
